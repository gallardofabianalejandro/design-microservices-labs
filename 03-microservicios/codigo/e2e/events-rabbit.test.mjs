// e2e de la unidad 9: publish/subscribe con RabbitMQ. Requiere el stack con el override del broker:
//   COMPOSE_FILES="compose.yml compose.rabbit.yml" docker compose -f compose.yml -f compose.rabbit.yml up -d --wait
// y correr con la misma variable: COMPOSE_FILES="compose.yml compose.rabbit.yml" node --test events-rabbit.test.mjs
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE = process.env.BASE_URL || 'http://localhost:8090';
const CWD = dirname(fileURLToPath(import.meta.url)) + '/..';
const compose = (...args) => execFileSync('docker', ['compose', ...(process.env.COMPOSE_FILES || '').split(' ').filter(Boolean).flatMap((f) => ['-f', f]), ...args], { cwd: CWD, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
const sql = (db, q) => compose('exec', '-T', 'postgres', 'psql', '-U', 'postgres', '-d', db, '-tA', '-c', q).trim();
const json = { 'Content-Type': 'application/json' };
const address = { firstName: 'Ana', lastName: 'Perez', emailAddress: 'ana@example.com', addressLine: 'Calle 1' };

async function waitFor(fn, what, tries = 60, ms = 1000) {
  for (let i = 0; i < tries; i++) {
    try { const v = await fn(); if (v) return v; } catch { /* sigue intentando */ }
    await new Promise((r) => setTimeout(r, ms));
  }
  throw new Error('timeout esperando ' + what);
}
async function newUser(prefix) {
  const creds = JSON.stringify({ username: prefix + '-' + Date.now() + '-' + Math.floor(Math.random() * 1e6), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  const token = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;
  const auth = { Authorization: 'Bearer ' + token };
  await waitFor(async () => (await fetch(BASE + '/api/v1/cart', { headers: auth })).status === 200, 'basket-service listo');
  return { token, auth };
}
const addItem = async (u, productId, quantity = 1) => {
  const version = (await fetch(BASE + '/api/v1/cart', { headers: u.auth })).headers.get('etag') ?? '"0"';
  return fetch(BASE + '/api/v1/cart/items/' + productId, { method: 'PUT', headers: { ...json, ...u.auth, 'If-Match': version }, body: JSON.stringify({ quantity }) });
};
const order = async (u, id) => (await fetch(BASE + '/api/v1/orders/' + id, { headers: u.auth })).json();
const settled = (u, id, tries = 150) => waitFor(async () => { const o = await order(u, id); return o.status && o.status !== 'PENDING' ? o : null; }, 'el pedido resuelto', tries);

const MGMT = 'http://127.0.0.1:15672/api';
const MGMT_AUTH = { Authorization: 'Basic ' + Buffer.from('eshop:' + (process.env.RABBITMQ_PASSWORD || 'eshop-rabbit-local')).toString('base64') };
const queue = async (name) => (await fetch(MGMT + '/queues/%2F/' + name, { headers: MGMT_AUTH })).json();
const ready = async (name) => (await queue(name)).messages_ready ?? 0;
const publish = (message, body) => fetch(MGMT + '/exchanges/%2F/orders.placed.v1/publish', {
  method: 'POST', headers: { ...json, ...MGMT_AUTH },
  body: JSON.stringify({ properties: { message_id: message, content_type: 'application/json', headers: { ce_id: message } }, routing_key: '', payload: body, payload_encoding: 'string' }),
});
const topSold = async (u) => Object.fromEntries((await (await fetch(BASE + '/api/v1/products/top-sold?limit=20', { headers: u.auth })).json()).map((r) => [r.productId, r.units]));
const units = async (u, productId) => (await topSold(u))[productId] ?? 0;
const orderBody = (id, user, productId, quantity) => JSON.stringify({ orderId: id, userName: user, cartVersion: 0, total: '1', items: [{ productId, name: 'e2e', quantity, unitPrice: '1' }] });
const RABBIT = await fetch(MGMT + '/overview', { headers: MGMT_AUTH }).then((r) => r.ok).catch(() => false);
const opts = { skip: RABBIT ? false : 'requiere el stack con compose.rabbit.yml (task up-rabbit)' };
let u;

before(async () => {
  if (!RABBIT) return;
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  for (const s of ['basket-service', 'catalog-service', 'stock-service', 'payment-service']) { try { compose('start', s); } catch { /* ya estaba */ } }
  u = await newUser('ev');
  await waitFor(async () => (await fetch(BASE + '/api/v1/products/top-sold', { headers: u.auth })).status === 200, 'catalog-service listo');
});

after(() => { if (RABBIT) { try { compose('start', 'catalog-service'); } catch { /* ya estaba */ } } });

test('un pedido confirmado llega a los dos suscriptores: basket vacia el carrito y catalog suma al ranking', opts, async () => {
  const before = await units(u, 3);
  assert.equal((await addItem(u, 3, 2)).status, 200);
  const res = await fetch(BASE + '/api/v1/orders', { method: 'POST', headers: { ...json, ...u.auth, 'Idempotency-Key': randomUUID() }, body: JSON.stringify({ shippingAddress: address }) });
  assert.equal(res.status, 201);
  const done = await settled(u, (await res.json()).id);
  assert.equal(done.status, 'CONFIRMED');

  await waitFor(async () => (await (await fetch(BASE + '/api/v1/cart', { headers: u.auth })).json()).items.length === 0, 'basket vacio el carrito');
  await waitFor(async () => (await units(u, 3)) === before + 2, 'catalog sumo las unidades');
});

test('catalog caido: su mensaje espera en la cola y se aplica cuando vuelve, sin perderse ni duplicarse', opts, async () => {
  const before = await units(u, 4);
  assert.equal((await addItem(u, 4, 3)).status, 200);
  compose('stop', 'catalog-service');
  const res = await fetch(BASE + '/api/v1/orders', { method: 'POST', headers: { ...json, ...u.auth, 'Idempotency-Key': randomUUID() }, body: JSON.stringify({ shippingAddress: address }) });
  assert.equal(res.status, 201);
  await settled(u, (await res.json()).id);
  await waitFor(async () => (await ready('catalog.orders.placed')) >= 1, 'el mensaje en la cola de catalog');

  compose('start', 'catalog-service');
  await waitFor(async () => (await units(u, 4)) === before + 3, 'catalog aplico el mensaje al volver', 120);
  await waitFor(async () => (await ready('catalog.orders.placed')) === 0, 'la cola de catalog quedo vacia');
});

test('el mismo mensaje publicado dos veces cuenta una sola vez (inbox)', opts, async () => {
  const before = await units(u, 5);
  const id = 'e2e-dup-' + Date.now();
  const body = orderBody(id, 'nadie-e2e', 5, 4);
  assert.equal((await publish(id, body)).status, 200);
  assert.equal((await publish(id, body)).status, 200);
  const markerBefore = await units(u, 6);
  const marker = 'e2e-marker-' + Date.now();
  await publish(marker, orderBody(marker, 'nadie-e2e', 6, 1));

  await waitFor(async () => (await units(u, 6)) === markerBefore + 1, 'el mensaje marcador procesado (llega despues del duplicado)');
  await waitFor(async () => (await units(u, 5)) === before + 4, 'una sola suma');
  await new Promise((r) => setTimeout(r, 2000));
  assert.equal(await units(u, 5), before + 4, 'el duplicado no sumo de nuevo');
});

test('un mensaje venenoso va a la cola de muertos de cada suscriptor y el flujo sigue', opts, async () => {
  const dlq = ['catalog.orders.placed.dlq', 'basket.orders.placed.dlq'];
  const before = await Promise.all(dlq.map(ready));
  await publish('e2e-poison-' + Date.now(), 'no es json');

  await waitFor(async () => (await Promise.all(dlq.map(ready))).every((n, i) => n === before[i] + 1), 'el mensaje en las dos colas de muertos', 30);
  const marker = 'e2e-after-poison-' + Date.now();
  const unitsBefore = await units(u, 7);
  await publish(marker, orderBody(marker, 'nadie-e2e', 7, 1));
  await waitFor(async () => (await units(u, 7)) === unitsBefore + 1, 'el flujo sigue despues del veneno');
});
