// e2e de la etapa 8: GraphQL de lectura del BFF por el borde y el gateway. Requiere el stack levantado.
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
const gql = (query, headers = { Authorization: 'Bearer ' + token }) =>
  fetch(BASE + '/graphql', { method: 'POST', headers: { ...json, ...headers }, body: JSON.stringify({ query }) });

before(async () => {
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  const creds = JSON.stringify({ username: 'e2e-bff-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  token = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;
  const etag = (await fetch(BASE + '/api/v1/cart', { headers: { Authorization: 'Bearer ' + token } })).headers.get('etag') ?? '"0"';
  const add = await fetch(BASE + '/api/v1/cart/items/1', { method: 'PUT', headers: { ...json, Authorization: 'Bearer ' + token, 'If-Match': etag }, body: JSON.stringify({ quantity: 2 }) });
  assert.ok(add.status < 300, 'agregar al carrito: ' + add.status);
});

after(async () => {
  try { compose('start', 'catalog-service'); } catch { /* ya estaba */ }
  await waitFor(async () => (await fetch(BASE + '/api/v1/products', { headers: { Authorization: 'Bearer ' + token } })).ok, 'el catalogo de vuelta', 150);
});

test('el catalogo por GraphQL pasa por el gateway y trae solo los campos pedidos', async () => {
  const res = await gql('{ products(size: 3) { totalElements content { id name } } }');
  assert.equal(res.status, 200);
  assert.equal(res.headers.get('x-upstream'), 'bff-service');
  const body = await res.json();
  assert.equal(body.errors, undefined);
  assert.equal(body.data.products.content.length, 3);
  assert.deepEqual(Object.keys(body.data.products.content[0]).sort(), ['id', 'name']);
});

test('el carrito viene con el producto resuelto en una sola consulta', async () => {
  const body = await (await gql('{ cart { total items { quantity product { name price } } } }')).json();
  assert.equal(body.errors, undefined);
  assert.ok(body.data.cart.items.length >= 1);
  assert.ok(body.data.cart.items[0].product.name);
});

test('los productos por ids vienen en una sola llamada por el gateway', async () => {
  const res = await fetch(BASE + '/api/v1/products/by-ids?ids=1,2,3,9999', { headers: { Authorization: 'Bearer ' + token } });
  assert.equal(res.status, 200);
  assert.deepEqual((await res.json()).map((p) => p.id).sort(), [1, 2, 3]);
});

test('el detalle de un pedido ajeno o inexistente lo atiende el BFF y responde 404', async () => {
  const res = await fetch(BASE + '/api/v1/orders/00000000-0000-4000-8000-000000000000/detail', { headers: { Authorization: 'Bearer ' + token } });
  assert.equal(res.status, 404);
  assert.equal(res.headers.get('x-upstream'), 'bff-service');
});

test('sin token el gateway responde 401 y la consulta no llega al BFF', async () => {
  const res = await gql('{ products { totalElements } }', {});
  assert.equal(res.status, 401);
});

test('catalogo caido: el carrito responde con producto null y un error UPSTREAM_UNAVAILABLE', async () => {
  compose('stop', 'catalog-service');
  let body;
  await waitFor(async () => {
    body = await (await gql('{ cart { items { quantity product { name } } } }')).json();
    return body.data?.cart?.items?.[0]?.product === null;
  }, 'el carrito degradado', 90);
  assert.ok(body.data.cart.items[0].quantity >= 1);
  assert.equal(body.errors[0].extensions.code, 'UPSTREAM_UNAVAILABLE');
  const orders = await (await gql('{ orders { id status } }')).json();
  assert.equal(orders.errors, undefined);
});
