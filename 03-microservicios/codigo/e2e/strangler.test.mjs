// e2e de las etapas 1 y 2 contra el borde (docker compose levantado). Sin dependencias: node --test e2e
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

before(async () => {
  await waitFor(async () => (await fetch(BASE + '/edge-health')).ok, 'el borde');
  const creds = JSON.stringify({ username: 'e2e-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  const login = await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds });
  token = (await login.json()).accessToken;
});

// Deja el stack como lo encontro aunque un test falle.
after(async () => {
  try { compose('start', 'catalog-service'); } catch { /* ya estaba levantado */ }
  await waitFor(async () => (await products()).ok, 'el catalogo de vuelta', 150);
});

test('strangler: el listado lo sirve catalog-service', async () => {
  const res = await products();
  assert.equal(res.status, 200);
  assert.equal(res.headers.get('x-upstream'), 'catalog-service');
  assert.equal(res.headers.get('cache-control'), 'max-age=60, private');
});

test('el resto de la API (identidad) la atiende el monolito por el gateway', async () => {
  const res = await fetch(BASE + '/api/auth/me', { headers: { Authorization: 'Bearer ' + token } });
  assert.equal(res.headers.get('x-upstream'), 'identity');
  assert.equal(res.status, 200);
});

test('sin token el gateway responde 401 sin llegar al servicio', async () => {
  const res = await fetch(BASE + '/api/v1/products');
  assert.equal(res.status, 401);
  assert.equal(res.headers.get('x-upstream'), null);
});

test('el borde conserva el X-Request-Id del cliente y genera uno si falta', async () => {
  const propio = await products('', { 'X-Request-Id': 'mi-id-123' });
  assert.equal(propio.headers.get('x-request-id'), 'mi-id-123');
  const generado = await products();
  assert.match(generado.headers.get('x-request-id') ?? '', /^[0-9a-f]{32}$/);
});

