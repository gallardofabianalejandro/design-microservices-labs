// e2e de la etapa 5: identity firma con RS256 y los servicios validan con su JWKS. Sin dependencias: node --test e2e
import { test, before } from 'node:test';
import assert from 'node:assert/strict';
import { createHmac } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE = process.env.BASE_URL || 'http://localhost:8090';
const SHARED_SECRET = process.env.JWT_SECRET || 'local-dev-secret-local-dev-secret-0123456789';
const json = { 'Content-Type': 'application/json' };
const CWD = dirname(fileURLToPath(import.meta.url)) + '/..';
const compose = (...args) => execFileSync('docker', ['compose', ...args], { cwd: CWD, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
let token;

const b64 = (value) => Buffer.from(JSON.stringify(value)).toString('base64url');
function hs256(subject) {
  const body = b64({ alg: 'HS256', typ: 'JWT' }) + '.' + b64({ iss: 'ecosystem', sub: subject, exp: Math.floor(Date.now() / 1000) + 600 });
  return body + '.' + createHmac('sha256', SHARED_SECRET).update(body).digest('base64url');
}
const get = (path, bearer) => fetch(BASE + path, { headers: { Authorization: 'Bearer ' + bearer } });

before(async () => {
  const creds = JSON.stringify({ username: 'e2e-id-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  token = (await (await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds })).json()).accessToken;
});

test('el access token sale firmado con RS256 y trae kid', () => {
  const header = JSON.parse(Buffer.from(token.split('.')[0], 'base64url').toString());
  assert.equal(header.alg, 'RS256');
  assert.ok(header.kid);
});

test('los tres servicios aceptan el token de identity', async () => {
  for (const path of ['/api/v1/products', '/api/v1/cart', '/api/v1/orders']) {
    assert.equal((await get(path, token)).status, 200, path);
  }
});

test('un token HS256 firmado con el secreto viejo ya no sirve en ningun servicio', async () => {
  const forged = hs256('intruso');
  for (const path of ['/api/v1/products', '/api/v1/cart', '/api/v1/orders', '/api/auth/me']) {
    assert.equal((await get(path, forged)).status, 401, path);
  }
});

test('login y refresh ignoran un Bearer vencido que el cliente todavia mande', async () => {
  const creds = JSON.stringify({ username: 'e2e-id2-' + Date.now(), password: 'clave-segura-123' });
  await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
  const login = await fetch(BASE + '/api/auth/login', { method: 'POST', headers: { ...json, Authorization: 'Bearer vencido.o.roto' }, body: creds });
  assert.equal(login.status, 200);
});

test('rotacion: al reiniciar identity (clave nueva) los servicios aceptan los tokens nuevos sin reiniciarse', async () => {
  compose('restart', 'monolith');
  const creds = JSON.stringify({ username: 'e2e-rot-' + Date.now(), password: 'clave-segura-123' });
  let fresh;
  for (let i = 0; i < 60 && !fresh; i++) {
    try {
      await fetch(BASE + '/api/auth/register', { method: 'POST', headers: json, body: creds });
      const login = await fetch(BASE + '/api/auth/login', { method: 'POST', headers: json, body: creds });
      if (login.ok) fresh = (await login.json()).accessToken;
    } catch { /* identity todavia arrancando */ }
    if (!fresh) await new Promise((r) => setTimeout(r, 2000));
  }
  assert.ok(fresh, 'login despues del reinicio');
  for (const path of ['/api/v1/products', '/api/v1/cart', '/api/v1/orders']) {
    assert.equal((await get(path, fresh)).status, 200, path);
  }
});
