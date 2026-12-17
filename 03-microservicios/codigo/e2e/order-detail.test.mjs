// e2e de la etapa 9: detalle de pedido compuesto (ordering + catalog) por el borde y el gateway. Requiere el stack levantado.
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
const ADDRESS = JSON.stringify({ shippingAddress: { firstName: 'Ana', lastName: 'Perez', emailAddress: 'ana@example.com', addressLine: 'Calle 1' } });
let token;
let orderId;

async function waitFor(fn, what, tries = 60) {
  for (let i = 0; i < tries; i++) {
    try { if (await fn()) return; } catch { /* sigue intentando */ }
    await new Promise((r) => setTimeout(r, 1000));
  }
  throw new Error('timeout esperando ' + what);
}
const auth = () => ({ Authorization: 'Bearer ' + token });
const detail = (id = orderId) => fetch(BASE + '/api/v1/orders/' + id + '/detail', { headers: auth() });

before(async () => {
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  const creds = JSON.stringify({ username: 'e2e9-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  token = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;
  const etag = (await fetch(BASE + '/api/v1/cart', { headers: auth() })).headers.get('etag') ?? '"0"';
  const add = await fetch(BASE + '/api/v1/cart/items/8', { method: 'PUT', headers: { ...json, ...auth(), 'If-Match': etag }, body: JSON.stringify({ quantity: 2 }) });
  assert.equal(add.status, 200);
  const order = await fetch(BASE + '/api/v1/orders', { method: 'POST', headers: { ...json, ...auth(), 'Idempotency-Key': randomUUID() }, body: ADDRESS });
  assert.equal(order.status, 201);
  orderId = (await order.json()).id;
});

after(async () => {
  try { compose('start', 'catalog-service'); } catch { /* ya estaba */ }
  await waitFor(async () => (await fetch(BASE + '/api/v1/products/8', { headers: auth() })).ok, 'el catalogo de vuelta', 150);
});

test('el detalle trae lo comprado y el estado actual del catalogo, atendido por el BFF', async () => {
  const res = await detail();
  assert.equal(res.status, 200);
  assert.equal(res.headers.get('x-upstream'), 'bff-service');
  const body = await res.json();
  assert.equal(body.id, orderId);
  assert.equal(body.partial, false);
  assert.equal(body.total, '39.98');
  assert.equal(body.lines.length, 1);
  assert.equal(body.lines[0].productId, 8);
  assert.equal(body.lines[0].quantity, 2);
  assert.equal(body.lines[0].catalog.status, 'FOUND');
  assert.ok(body.lines[0].catalog.currentPrice);
});

test('con el catalogo caido el detalle responde 200 con partial y el pedido intacto', async () => {
  compose('stop', 'catalog-service');
  const res = await detail();
  assert.equal(res.status, 200);
  const body = await res.json();
  assert.equal(body.partial, true);
  assert.equal(body.lines[0].catalog.status, 'UNAVAILABLE');
  assert.equal(body.total, '39.98');
});

test('el detalle de un pedido con id invalido responde 400 y sin token 401', async () => {
  compose('start', 'catalog-service');
  assert.equal((await detail('no-es-uuid')).status, 400);
  assert.equal((await fetch(BASE + '/api/v1/orders/' + orderId + '/detail')).status, 401);
});
