// e2e de la etapa 2: el carrito del monolito consulta a catalog-service por HTTP. Requiere el stack levantado.
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE = process.env.BASE_URL || 'http://localhost:8090';
const CWD = dirname(fileURLToPath(import.meta.url)) + '/..';
const compose = (...args) => execFileSync('docker', ['compose', ...args], { cwd: CWD, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
const json = { 'Content-Type': 'application/json' };
let token;

async function waitFor(fn, what, tries = 60) {
  for (let i = 0; i < tries; i++) {
    try { if (await fn()) return; } catch { /* sigue intentando */ }
    await new Promise((r) => setTimeout(r, 1000));
  }
  throw new Error('timeout esperando ' + what);
}
const auth = () => ({ Authorization: 'Bearer ' + token });
const cart = () => fetch(BASE + '/api/v1/cart', { headers: auth() });
const setQty = async (productId, quantity = 1) => {
  const version = ((await cart()).headers.get('etag') ?? '"0"');
  return fetch(BASE + '/api/v1/cart/items/' + productId, {
    method: 'PUT', headers: { ...json, ...auth(), 'If-Match': version }, body: JSON.stringify({ quantity }),
  });
};

before(async () => {
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  try { compose('start', 'basket-service', 'catalog-service'); } catch { /* ya estaban */ }
  const creds = JSON.stringify({ username: 'e2e2-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  token = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;
  await waitFor(async () => (await cart()).status === 200, 'basket-service listo');
});

// Deja el catalogo levantado aunque un test falle.
after(async () => {
  try { compose('start', 'catalog-service'); } catch { /* ya estaba levantado */ }
});

test('agregar al carrito consulta el catalogo con el token del usuario', async () => {
  const res = await setQty(8, 2);
  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.items[0].name, 'Camping Lantern');
  assert.equal(body.items[0].unitPrice, '19.99');
});

test('producto inexistente: 404 PRODUCT_NOT_FOUND (no es una falla del catalogo)', async () => {
  const res = await setQty(999);
  assert.equal(res.status, 404);
  assert.equal((await res.json()).errorCode, 'PRODUCT_NOT_FOUND');
});

// Necesita el stack con OBSERVABILITY_ENABLED=true y --profile obs (Tempo en Grafana :3000); si no, se omite.
test('la traza viaja: un mismo traceId tiene spans del monolito y de catalog-service', async (t) => {
  const grafana = process.env.GRAFANA_URL || 'http://localhost:3000';
  const g = { Authorization: 'Basic ' + Buffer.from('admin:admin').toString('base64') };
  let tempo;
  try { tempo = (await (await fetch(grafana + '/api/datasources', { headers: g })).json()).find((d) => d.type === 'tempo'); } catch { /* sin Grafana */ }
  if (!tempo) return t.skip('sin Grafana/Tempo: levantar con --profile obs y OBSERVABILITY_ENABLED=true');
  const traceId = 'c0ffee00' + Date.now().toString(16).padStart(24, '0').slice(-24);
  const version = (await cart()).headers.get('etag');
  const res = await fetch(BASE + '/api/v1/cart/items/3', {
    method: 'PUT', headers: { ...json, ...auth(), 'If-Match': version, traceparent: '00-' + traceId + '-b7ad6b7169203331-01' },
    body: JSON.stringify({ quantity: 1 }),
  });
  assert.equal(res.status, 200);
  await waitFor(async () => {
    const x = await fetch(grafana + '/api/datasources/proxy/uid/' + tempo.uid + '/api/traces/' + traceId, { headers: g });
    const txt = x.ok ? await x.text() : '';
    return txt.includes('"catalog-service"') && txt.includes('"eshop-monolith"');
  }, 'los spans de los dos servicios en Tempo', 30);
});

test('catalogo caido: agregar falla rapido con 503 y Retry-After; el resto sigue', async () => {
  compose('stop', 'catalog-service');
  const started = Date.now();
  const res = await setQty(1);
  const took = Date.now() - started;
  assert.equal(res.status, 503);
  assert.ok(res.headers.get('retry-after'));
  assert.equal((await res.json()).errorCode, 'CATALOG_UNAVAILABLE');
  assert.ok(took < 4000, 'tardo ' + took + ' ms');
  assert.equal((await cart()).status, 200);
  assert.ok((await fetch(BASE + '/api/v1/products', { headers: auth() })).status >= 500, 'el listado depende solo del catalogo');
});

test('circuito abierto: tras fallos seguidos responde de inmediato sin esperar al catalogo', async () => {
  for (let i = 0; i < 6; i++) await setQty(1);
  const started = Date.now();
  const res = await setQty(1);
  assert.equal(res.status, 503);
  assert.ok(Date.now() - started < 500, 'con el circuito abierto debe responder de inmediato');
});

test('recuperacion: al volver el catalogo y vencer la pausa del circuito, agregar funciona de nuevo', async () => {
  compose('start', 'catalog-service');
  await waitFor(async () => (await setQty(1)).status === 200, 'agregar funcionando de nuevo', 90);
});
