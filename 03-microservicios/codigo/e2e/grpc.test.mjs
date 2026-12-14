// e2e de la etapa 8: ordering habla gRPC con stock (STOCK_TRANSPORT=grpc) y el resultado de la saga es el mismo que con REST.
// Requiere el stack levantado. Al final restaura ordering con transport rest.
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE = process.env.BASE_URL || 'http://localhost:8090';
const CWD = dirname(fileURLToPath(import.meta.url)) + '/..';
const compose = (env, ...args) => execFileSync('docker', ['compose', ...args], {
  cwd: CWD, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'], env: { ...process.env, ...env },
});
const sql = (db, q) => compose({}, 'exec', '-T', 'postgres', 'psql', '-U', 'postgres', '-d', db, '-tA', '-c', q).trim();
const json = { 'Content-Type': 'application/json' };
const address = { firstName: 'Ana', lastName: 'Perez', emailAddress: 'ana@example.com', addressLine: 'Calle 1' };
let token;

async function waitFor(fn, what, tries = 60) {
  for (let i = 0; i < tries; i++) {
    try { const v = await fn(); if (v) return v; } catch { /* sigue intentando */ }
    await new Promise((r) => setTimeout(r, 1000));
  }
  throw new Error('timeout esperando ' + what);
}
const auth = () => ({ Authorization: 'Bearer ' + token });
const cart = () => fetch(BASE + '/api/v1/cart', { headers: auth() });
const addItem = async (productId, quantity = 1) => {
  const version = (await cart()).headers.get('etag') ?? '"0"';
  return fetch(BASE + '/api/v1/cart/items/' + productId, {
    method: 'PUT', headers: { ...json, ...auth(), 'If-Match': version }, body: JSON.stringify({ quantity }),
  });
};
const checkout = () => fetch(BASE + '/api/v1/orders', {
  method: 'POST', headers: { ...json, ...auth(), 'Idempotency-Key': randomUUID() },
  body: JSON.stringify({ shippingAddress: address }),
});
const order = async (id) => (await fetch(BASE + '/api/v1/orders/' + id, { headers: auth() })).json();
const settled = (id) => waitFor(async () => { const o = await order(id); return o.status !== 'PENDING' ? o : null; }, 'el pedido resuelto', 150);
const available = (productId) => Number(sql('stock', 'select available from stock.stock_items where product_id = ' + productId));
const orderingUp = (transport) => {
  compose({ STOCK_TRANSPORT: transport }, 'up', '-d', '--no-deps', 'ordering-service');
  return waitFor(async () => (await fetch(BASE + '/api/v1/orders', { headers: auth() })).status === 200, 'ordering-service con transport ' + transport, 120);
};

before(async () => {
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  for (const s of ['basket-service', 'stock-service', 'payment-service', 'kafka']) { try { compose({}, 'start', s); } catch { /* ya estaba */ } }
  const creds = JSON.stringify({ username: 'e2e8-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  token = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;
  await waitFor(async () => (await cart()).status === 200, 'basket-service listo');
  await orderingUp('grpc');
});

// Restaura el transporte por defecto aunque un test falle.
after(async () => {
  try { sql('stock', 'update stock.stock_items set available = 100 where product_id = 5'); } catch { /* sin stack */ }
  await orderingUp('rest');
});

test('ordering usa gRPC hacia stock', () => {
  const env = compose({}, 'exec', '-T', 'ordering-service', 'printenv', 'STOCK_TRANSPORT').trim();
  assert.equal(env, 'grpc');
});

test('pedido feliz con gRPC: CONFIRMED y el stock se descuenta igual que con rest', async () => {
  const before = available(3);
  assert.equal((await addItem(3, 2)).status, 200);

  const res = await checkout();
  assert.equal(res.status, 201);
  const created = await res.json();
  assert.equal(created.status, 'PENDING');

  const done = await settled(created.id);
  assert.equal(done.status, 'CONFIRMED');
  assert.equal(available(3), before - 2);
});

test('sin stock con gRPC: REJECTED con motivo y no se cobra, igual que con rest', async () => {
  sql('stock', 'update stock.stock_items set available = 0 where product_id = 5');
  assert.equal((await addItem(5, 1)).status, 200);

  const created = await (await checkout()).json();
  const done = await settled(created.id);

  assert.equal(done.status, 'REJECTED');
  assert.match(done.rejectionReason, /stock/i);
  assert.equal(sql('payment', "select count(*) from payment.payments where order_id = '" + created.id + "'"), '0');
});
