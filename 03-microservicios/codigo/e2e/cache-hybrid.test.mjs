// e2e de la unidad 10: cache hibrida (L1 local + L2 Redis) con dos instancias de catalog. Requiere el override:
//   COMPOSE_FILES="compose.yml compose.hybrid.yml" docker compose -f compose.yml -f compose.hybrid.yml up -d --wait
// y correr con la misma variable: COMPOSE_FILES="compose.yml compose.hybrid.yml" node --test cache-hybrid.test.mjs
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE = process.env.BASE_URL || 'http://localhost:8090';
const B = process.env.CATALOG_B_URL || 'http://127.0.0.1:18081';
const CWD = dirname(fileURLToPath(import.meta.url)) + '/..';
const compose = (...args) => execFileSync('docker', ['compose', ...(process.env.COMPOSE_FILES || '').split(' ').filter(Boolean).flatMap((f) => ['-f', f]), ...args], { cwd: CWD, encoding: 'utf8' });
const sql = (db, q) => compose('exec', '-T', 'postgres', 'psql', '-U', 'postgres', '-d', db, '-tA', '-c', q).trim();
const json = { 'Content-Type': 'application/json' };
const PRODUCT = 9;

async function waitFor(fn, what, tries = 60, ms = 1000) {
  for (let i = 0; i < tries; i++) {
    try { const v = await fn(); if (v) return v; } catch { /* sigue intentando */ }
    await new Promise((r) => setTimeout(r, ms));
  }
  throw new Error('timeout esperando ' + what);
}
const HYBRID = await fetch(B + '/actuator/health/readiness').then((r) => r.ok).catch(() => false);
const opts = { skip: HYBRID ? false : 'requiere el stack con compose.hybrid.yml (task up-hybrid)' };
let admin;
let original;

const price = async (base) => (await (await fetch(base + '/api/v1/products/' + PRODUCT, { headers: admin })).json()).price;
const setPrice = (value) => fetch(BASE + '/api/v1/products/' + PRODUCT + '/price', { method: 'PUT', headers: { ...json, ...admin }, body: JSON.stringify({ price: value }) });

before(async () => {
  if (!HYBRID) return;
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  const creds = JSON.stringify({ username: 'adm-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  sql('eshop', "update identity.app_user set roles = 'USER,ADMIN' where username = '" + JSON.parse(creds).username + "'");
  const token = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;
  admin = { Authorization: 'Bearer ' + token };
  original = await waitFor(async () => price(BASE), 'catalog-service listo');
});

after(async () => { if (HYBRID && original) await setPrice(original); });

test('un cambio de precio en una instancia se ve en la otra en segundos, sin esperar el vencimiento del L1', opts, async () => {
  assert.equal(await price(B), original, 'la segunda instancia lee y llena su cache local');
  const next = (Number(original) + 1.25).toFixed(2);

  assert.equal((await setPrice(next)).status, 200);

  await waitFor(async () => (await price(B)) === next, 'la segunda instancia ve el precio nuevo', 30, 200);
});

test('el cache compartido vive en Redis: la entrada del producto existe y se vacia al cambiar el precio', opts, async () => {
  assert.equal((await setPrice(original)).status, 200);
  assert.equal(await price(BASE), original);
  const keys = () => compose('exec', '-T', 'redis', 'redis-cli', 'keys', '*product*');
  await waitFor(async () => keys().includes('product'), 'la entrada en Redis');

  assert.equal((await setPrice((Number(original) + 2).toFixed(2))).status, 200);

  assert.equal(await price(B), (Number(original) + 2).toFixed(2));
});

test('solo un ADMIN cambia precios', opts, async () => {
  const creds = JSON.stringify({ username: 'usr-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  const token = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;

  const res = await fetch(BASE + '/api/v1/products/' + PRODUCT + '/price', { method: 'PUT', headers: { ...json, Authorization: 'Bearer ' + token }, body: JSON.stringify({ price: '1.00' }) });

  assert.equal(res.status, 403);
});
