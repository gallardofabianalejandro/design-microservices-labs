// e2e de la unidad 9 (escalado con estado): dos instancias de ordering-service; se mata una en pleno checkout y ningun
// pedido se pierde ni se duplica. Requiere el stack con el override de alta disponibilidad:
//   COMPOSE_FILES="compose.yml compose.ha.yml" docker compose -f compose.yml -f compose.ha.yml up -d --wait
// y correr con la misma variable: COMPOSE_FILES="compose.yml compose.ha.yml" node --test ha-ordering.test.mjs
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

const USERS = 6;
const PRODUCT = 6;
const available = () => Number(sql('stock', 'select available from stock.stock_items where product_id = ' + PRODUCT));

const HA = (() => { try { return compose('ps', '-a', '--format', '{{.Service}}').includes('ordering-service-b'); } catch { return false; } })();
const opts = { skip: HA ? false : 'requiere el stack con compose.ha.yml (task up-ha)' };

before(async () => {
  if (!HA) return;
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  for (const s of ['ordering-service', 'ordering-service-b', 'basket-service', 'stock-service', 'payment-service']) { try { compose('start', s); } catch { /* ya estaba */ } }
  await waitFor(async () => compose('ps', '--format', '{{.Service}} {{.Health}}').includes('ordering-service-b healthy'), 'la segunda instancia (levantar con compose.ha.yml)', 90);
});

after(() => { if (HA) { try { compose('start', 'ordering-service'); } catch { /* ya estaba */ } } });

test('se mata una instancia de ordering en pleno checkout: todos los pedidos se confirman una sola vez', opts, async () => {
  const stockBefore = available();
  const users = await Promise.all(Array.from({ length: USERS }, async () => {
    const u = await newUser('ha');
    assert.equal((await addItem(u, PRODUCT, 1)).status, 200);
    return { ...u, key: randomUUID() };
  }));

  const placeOrder = async (u) => {
    for (let attempt = 0; attempt < 60; attempt++) {
      try {
        const res = await fetch(BASE + '/api/v1/orders', { method: 'POST', headers: { ...json, ...u.auth, 'Idempotency-Key': u.key }, body: JSON.stringify({ shippingAddress: address }) });
        if (res.status === 201 || res.status === 200) return (await res.json()).id;
      } catch { /* conexion cortada por la caida: se reintenta con la misma clave */ }
      await new Promise((r) => setTimeout(r, 1000));
    }
    throw new Error('el checkout nunca respondio');
  };

  const placing = users.map(placeOrder);
  await new Promise((r) => setTimeout(r, 150));
  compose('kill', 'ordering-service');
  const ids = await Promise.all(placing);

  assert.equal(new Set(ids).size, USERS, 'cada usuario tiene su propio pedido');
  for (let i = 0; i < USERS; i++) {
    const done = await settled(users[i], ids[i], 200);
    assert.equal(done.status, 'CONFIRMED', 'pedido ' + ids[i]);
  }
  const list = ids.map((id) => "'" + id + "'").join(',');
  assert.equal(sql('ordering', 'select count(*) from ordering.shop_order where id in (' + list + ')'), String(USERS), 'ni duplicados ni faltantes');
  assert.equal(sql('payment', 'select count(*) from payment.payments where order_id in (' + list + ')'), String(USERS), 'un cobro por pedido');
  assert.equal(available(), stockBefore - USERS, 'el stock bajo exactamente una vez por pedido');
});
