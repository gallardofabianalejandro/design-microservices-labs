// e2e de las etapas 3 y 6: ordering lee el carrito por HTTP y publica OrderPlaced (outbox + Kafka); basket lo vacia al consumirlo. Requiere el stack levantado.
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

async function waitFor(fn, what, tries = 60) {
  for (let i = 0; i < tries; i++) {
    try { if (await fn()) return; } catch { /* sigue intentando */ }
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
const checkout = (key) => fetch(BASE + '/api/v1/orders', { method: 'POST', headers: { ...json, ...auth(), 'Idempotency-Key': key }, body: ADDRESS });
const emptyCart = async () => (await (await cart()).json()).items.length === 0;
const orders = async () => (await (await fetch(BASE + '/api/v1/orders', { headers: auth() })).json()).totalElements;

before(async () => {
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  try { compose('start', 'basket-service', 'catalog-service', 'kafka'); } catch { /* ya estaban */ }
  const creds = JSON.stringify({ username: 'e2e3-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  token = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;
  await waitFor(async () => (await cart()).status === 200, 'basket-service listo');
  // el carrito responde aun con el catalogo caido: se espera a que agregar funcione (pudo quedar arrancando)
  await waitFor(async () => (await addItem(8, 1)).status === 200, 'catalog-service listo', 150);
});

after(async () => {
  try { compose('start', 'basket-service', 'catalog-service', 'kafka'); } catch { /* ya estaba levantado */ }
  await waitFor(async () => (await cart()).status === 200, 'basket-service de vuelta', 150);
});

test('el carrito lo atiende basket-service por el borde', async () => {
  const res = await cart();
  assert.equal(res.status, 200);
  assert.equal(res.headers.get('x-upstream'), 'basket-service');
});

test('checkout: crea el pedido leyendo el carrito y lo vacia; reintento con la misma clave devuelve el mismo pedido', async () => {
  assert.equal((await addItem(8, 2)).status, 200);
  const key = randomUUID();

  const first = await checkout(key);
  assert.equal(first.status, 201);
  const order = await first.json();
  assert.equal(order.total, '39.98');
  await waitFor(emptyCart, 'el carrito vacio por el evento');

  const again = await checkout(key);
  assert.equal(again.status, 200);
  assert.equal(again.headers.get('idempotency-replayed'), 'true');
  assert.equal(again.headers.get('location'), first.headers.get('location'));
  assert.equal(await orders(), 1);
});

test('basket-service caido: el checkout falla rapido con 503, no crea pedido y el reintento con la misma clave funciona al volver', async () => {
  assert.equal((await addItem(1, 1)).status, 200);
  const before = await orders();
  const key = randomUUID();
  compose('stop', 'basket-service');

  const started = Date.now();
  const res = await checkout(key);
  const took = Date.now() - started;
  assert.equal(res.status, 503);
  assert.ok(res.headers.get('retry-after'));
  assert.equal((await res.json()).errorCode, 'BASKET_UNAVAILABLE');
  assert.ok(took < 6000, 'tardo ' + took + ' ms');
  assert.equal(await orders(), before, 'no se creo ningun pedido');

  compose('start', 'basket-service');
  await waitFor(async () => (await cart()).status === 200, 'basket-service de vuelta', 150);
  const retried = await checkout(key);
  assert.equal(retried.status, 201);
  assert.equal(await orders(), before + 1);
  await waitFor(emptyCart, 'el carrito vacio por el evento');
});

test('Kafka caido durante el checkout: el pedido se crea y el carrito se vacia cuando el broker vuelve', async () => {
  assert.equal((await addItem(2, 1)).status, 200);
  const before = await orders();
  compose('stop', 'kafka');

  const res = await checkout(randomUUID());
  assert.equal(res.status, 201);
  assert.equal(await orders(), before + 1);
  await new Promise((r) => setTimeout(r, 3000));
  assert.equal(await emptyCart(), false, 'sin broker el carrito sigue lleno');

  compose('start', 'kafka');
  await waitFor(emptyCart, 'el carrito vacio al volver Kafka', 120);
});

test('aislamiento: con basket-service caido siguen el login y la lista de pedidos', async () => {
  compose('stop', 'basket-service');
  assert.equal((await fetch(BASE + '/api/auth/me', { headers: auth() })).status, 200);
  assert.equal((await fetch(BASE + '/api/v1/orders', { headers: auth() })).status, 200);
  assert.ok((await cart()).status >= 500);
});
