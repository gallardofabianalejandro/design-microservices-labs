// e2e de la etapa 7: el checkout es una saga (stock -> cobro -> confirmar). Requiere el stack levantado.
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE = process.env.BASE_URL || 'http://localhost:8090';
const CWD = dirname(fileURLToPath(import.meta.url)) + '/..';
const compose = (...args) => execFileSync('docker', ['compose', ...args], { cwd: CWD, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
const sql = (db, q) => compose('exec', '-T', 'postgres', 'psql', '-U', 'postgres', '-d', db, '-tA', '-c', q).trim();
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
const checkout = (paymentToken) => fetch(BASE + '/api/v1/orders', {
  method: 'POST', headers: { ...json, ...auth(), 'Idempotency-Key': randomUUID() },
  body: JSON.stringify({ shippingAddress: address, ...(paymentToken ? { paymentToken } : {}) }),
});
const order = async (id) => (await fetch(BASE + '/api/v1/orders/' + id, { headers: auth() })).json();
const settled = (id) => waitFor(async () => { const o = await order(id); return o.status !== 'PENDING' ? o : null; }, 'el pedido resuelto', 150);
const available = (productId) => Number(sql('stock', 'select available from stock.stock_items where product_id = ' + productId));
const emptyCart = async () => (await (await cart()).json()).items.length === 0;

before(async () => {
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  for (const s of ['basket-service', 'stock-service', 'payment-service', 'kafka']) { try { compose('start', s); } catch { /* ya estaba */ } }
  const creds = JSON.stringify({ username: 'e2e7-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  token = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;
  await waitFor(async () => (await cart()).status === 200, 'basket-service listo');
});

after(() => { for (const s of ['stock-service', 'payment-service']) { try { compose('start', s); } catch { /* ya estaba */ } } });

test('pedido feliz: nace PENDING, la saga lo confirma, descuenta el stock y vacia el carrito', async () => {
  const before = available(3);
  assert.equal((await addItem(3, 2)).status, 200);

  const res = await checkout();
  assert.equal(res.status, 201);
  const created = await res.json();
  assert.equal(created.status, 'PENDING');

  const done = await settled(created.id);
  assert.equal(done.status, 'CONFIRMED');
  assert.equal(available(3), before - 2);
  await waitFor(emptyCart, 'el carrito vacio por el evento');
});

test('tarjeta rechazada: el pedido queda REJECTED con motivo, el stock se libera y el carrito se conserva', async () => {
  const before = available(4);
  assert.equal((await addItem(4, 1)).status, 200);

  const created = await (await checkout('tok_declined')).json();
  const done = await settled(created.id);

  assert.equal(done.status, 'REJECTED');
  assert.match(done.rejectionReason, /rechazado/i);
  assert.equal(available(4), before, 'el stock reservado se devolvio');
  assert.equal(await emptyCart(), false, 'el carrito sigue para reintentar con otra tarjeta');
});

test('sin stock: el pedido queda REJECTED y no se cobra', async () => {
  sql('stock', 'update stock.stock_items set available = 0 where product_id = 5');
  try {
    await waitFor(async () => (await (await cart()).json()).items.every((i) => i.productId !== 4) || true, 'carrito');
    assert.equal((await addItem(5, 1)).status, 200);

    const created = await (await checkout()).json();
    const done = await settled(created.id);

    assert.equal(done.status, 'REJECTED');
    assert.match(done.rejectionReason, /stock/i);
    assert.equal(sql('payment', "select count(*) from payment.payments where order_id = '" + created.id + "'"), '0');
  } finally {
    sql('stock', 'update stock.stock_items set available = 100 where product_id = 5');
  }
});

test('stock-service caido: el pedido queda PENDING y la saga lo termina cuando vuelve', async () => {
  compose('stop', 'stock-service');
  const created = await (await checkout()).json();
  assert.equal(created.status, 'PENDING');
  await new Promise((r) => setTimeout(r, 4000));
  assert.equal((await order(created.id)).status, 'PENDING', 'sigue pendiente mientras el servicio esta caido');

  compose('start', 'stock-service');
  const done = await settled(created.id);
  assert.equal(done.status, 'CONFIRMED');
});
