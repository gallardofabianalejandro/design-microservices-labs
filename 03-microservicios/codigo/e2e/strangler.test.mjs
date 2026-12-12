// e2e de la etapa 1 contra el borde (docker compose levantado). Sin dependencias: node --test e2e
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
const products = (query = '', headers = {}) => fetch(BASE + '/api/v1/products' + query, { headers: { Authorization: 'Bearer ' + token, ...headers } });
const useUpstream = (name) => {
  execFileSync('docker', ['compose', 'up', '-d', '--force-recreate', '--no-deps', 'edge'], { cwd: CWD, env: { ...process.env, CATALOG_UPSTREAM: name }, stdio: 'ignore' });
};

before(async () => {
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  const creds = JSON.stringify({ username: 'e2e-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  const login = await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds });
  token = (await login.json()).accessToken;
});

// Deja el stack como lo encontro aunque un test falle.
after(async () => {
  useUpstream('catalog-service');
  try { compose('start', 'catalog-service'); } catch { /* ya estaba levantado */ }
  await waitFor(async () => (await products()).ok, 'el catalogo de vuelta');
});

test('strangler: el listado lo sirve catalog-service', async () => {
  const res = await products();
  assert.equal(res.status, 200);
  assert.equal(res.headers.get('x-upstream'), 'catalog-service');
  assert.equal(res.headers.get('cache-control'), 'max-age=60, private');
});

test('el resto de la API sigue en el monolito', async () => {
  const res = await fetch(BASE + '/api/v1/cart', { headers: { Authorization: 'Bearer ' + token } });
  assert.equal(res.headers.get('x-upstream'), 'monolith');
  assert.equal(res.status, 200);
});

test('sin token catalog-service responde 401 (no confia en el borde)', async () => {
  const res = await fetch(BASE + '/api/v1/products');
  assert.equal(res.status, 401);
  assert.equal(res.headers.get('x-upstream'), 'catalog-service');
});

test('el borde conserva el X-Request-Id del cliente y genera uno si falta', async () => {
  const propio = await products('', { 'X-Request-Id': 'mi-id-123' });
  assert.equal(propio.headers.get('x-request-id'), 'mi-id-123');
  const generado = await products();
  assert.match(generado.headers.get('x-request-id') ?? '', /^[0-9a-f]{32}$/);
});

test('paridad: catalog-service y el monolito devuelven el mismo JSON', async () => {
  const nuevo = await (await products('?page=0&size=20')).json();
  useUpstream('monolith');
  await waitFor(async () => (await products()).headers.get('x-upstream') === 'monolith', 'el borde apuntando al monolito');
  const viejo = await (await products('?page=0&size=20')).json();
  assert.deepEqual(nuevo, viejo);
  assert.equal(nuevo.totalElements, 9);
});

test('rollback: con CATALOG_UPSTREAM=monolith el catalogo lo atiende el monolito', async () => {
  const res = await products();
  assert.equal(res.status, 200);
  assert.equal(res.headers.get('x-upstream'), 'monolith');
});

test('vuelta al servicio nuevo', async () => {
  useUpstream('catalog-service');
  await waitFor(async () => (await products()).headers.get('x-upstream') === 'catalog-service', 'el borde apuntando a catalog-service');
});

test('aislamiento de datos: catalog_svc entra a su base pero no a la del monolito', () => {
  const psql = (db) => compose('exec', '-T', '-e', 'PGPASSWORD=' + (process.env.CATALOG_DB_PASSWORD || 'catalog-local'), 'postgres',
    'psql', '-h', '127.0.0.1', '-U', 'catalog_svc', '-d', db, '-tAc', 'select 1');
  assert.equal(psql('catalog').trim(), '1'); // control positivo: la contrasena es correcta
  assert.throws(() => psql('eshop'), (err) => /permission denied for database "eshop"/.test(String(err.stderr)));
});

test('aislamiento de fallas: con catalog-service caido, login y carrito siguen', async () => {
  compose('stop', 'catalog-service');
  const catalogo = await products();
  assert.ok([502, 503, 504].includes(catalogo.status), 'catalogo caido -> ' + catalogo.status);
  const cart = await fetch(BASE + '/api/v1/cart', { headers: { Authorization: 'Bearer ' + token } });
  assert.equal(cart.status, 200);
  const creds = JSON.stringify({ username: 'e2e-b-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  const login = await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds });
  assert.equal(login.status, 200);
});
