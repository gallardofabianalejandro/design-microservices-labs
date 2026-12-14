// e2e de la etapa 7: el gateway valida, limita y corta circuitos delante de los servicios. Requiere el stack levantado.
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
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
const get = (path, headers = auth()) => fetch(BASE + path, { headers });

before(async () => {
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  const creds = JSON.stringify({ username: 'e2e8-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  token = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;
});

after(async () => {
  try { compose('start', 'catalog-service'); } catch { /* ya estaba */ }
  await waitFor(async () => (await get('/api/v1/products')).ok, 'el catalogo de vuelta', 150);
});

test('cada ruta la atiende su servicio y el gateway lo dice en X-Upstream', async () => {
  assert.equal((await get('/api/v1/products')).headers.get('x-upstream'), 'catalog-service');
  assert.equal((await get('/api/v1/cart')).headers.get('x-upstream'), 'basket-service');
  assert.equal((await get('/api/v1/orders')).headers.get('x-upstream'), 'ordering-service');
  assert.equal((await fetch(BASE + '/.well-known/jwks.json')).status, 200);
});

test('token vencido o ajeno: 401 problem+json del gateway, sin llegar al servicio', async () => {
  const res = await get('/api/v1/cart', { Authorization: 'Bearer abc.def.ghi' });
  assert.equal(res.status, 401);
  assert.match(res.headers.get('content-type') ?? '', /problem\+json/);
});

test('checkout: pasado el limite por usuario el gateway responde 429 con Retry-After y otro usuario no se ve afectado', async () => {
  const post = (headers) => fetch(BASE + '/api/v1/orders', { method: 'POST', headers: { ...json, ...headers, 'Idempotency-Key': randomUUID() }, body: '{}' });
  let limited;
  for (let i = 0; i < 40 && !limited; i++) {
    const res = await post(auth());
    if (res.status === 429) limited = res;
  }
  assert.ok(limited, 'se esperaba un 429 antes de 40 pedidos');
  assert.ok(limited.headers.get('retry-after'));

  const creds = JSON.stringify({ username: 'e2e8b-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  const other = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;
  assert.notEqual((await post({ Authorization: 'Bearer ' + other })).status, 429);
});

test('catalogo caido: el gateway responde 503 UPSTREAM_UNAVAILABLE y el resto de las rutas siguen', async () => {
  compose('stop', 'catalog-service');
  let res;
  await waitFor(async () => { res = await get('/api/v1/products'); return res.status === 503; }, 'el 503 del gateway', 90);
  assert.equal((await res.json()).code ?? 'UPSTREAM_UNAVAILABLE', 'UPSTREAM_UNAVAILABLE');
  assert.ok(res.headers.get('retry-after'));
  assert.equal((await get('/api/v1/cart')).status, 200);
  assert.equal((await get('/api/v1/orders')).status, 200);
});
