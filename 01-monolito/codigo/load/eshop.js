// Compra tipica: ver catalogo, ver carrito, agregar un producto y, cada 5 vueltas, confirmar el pedido.
import http from 'k6/http';
import { check, fail, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8088';
const VUS = Number(__ENV.VUS || 40);
const WARMUP = Number(__ENV.WARMUP_SECONDS || 60);
const json = { 'Content-Type': 'application/json' };

export const options = {
  setupTimeout: '5m',
  summaryTrendStats: ['med', 'p(95)', 'max'],
  scenarios: {
    // El calentamiento deja que la JVM compile antes de medir.
    calentamiento: { executor: 'constant-vus', vus: VUS, duration: `${WARMUP}s`, gracefulStop: '5s', tags: { fase: 'calentamiento' } },
    medicion: { executor: 'constant-vus', vus: VUS, duration: __ENV.DURATION || '60s', startTime: `${WARMUP + 10}s`, tags: { fase: 'medicion' } },
  },
  thresholds: {
    'http_req_duration{fase:medicion}': [],
    'http_reqs{fase:medicion}': [],
    'http_req_failed{fase:medicion}': ['rate<0.01'],
  },
};

export function setup() {
  let up = false;
  for (let i = 0; i < 120 && !up; i++) {
    up = http.get(`${BASE}/actuator/health`).status === 200;
    if (!up) sleep(2);
  }
  if (!up) fail('la API no respondio');
  // Un usuario por VU (los dos escenarios usan VUs distintos): asi no compiten por el mismo carrito.
  const run = Date.now();
  const tokens = [];
  for (let i = 0; i < VUS * 2; i++) {
    const body = JSON.stringify({ username: `k6-${run}-${i}`, password: 'carga-local-123' });
    http.post(`${BASE}/api/auth/register`, body, { headers: json });
    const login = http.post(`${BASE}/api/auth/login`, body, { headers: json });
    if (login.status !== 200) fail(`login ${login.status}`);
    tokens.push(login.json('accessToken'));
  }
  return { tokens };
}

export default function ({ tokens }) {
  const auth = { Authorization: `Bearer ${tokens[(__VU - 1) % tokens.length]}` };

  const products = http.get(`${BASE}/api/v1/products?size=20`, { headers: auth });
  check(products, { 'catalogo 200': (r) => r.status === 200 });

  const cart = http.get(`${BASE}/api/v1/cart`, { headers: auth });
  check(cart, { 'carrito 200': (r) => r.status === 200 });

  const items = products.status === 200 ? products.json('content') : [];
  if (!items.length || cart.status !== 200) return;
  const product = items[__ITER % items.length];
  const put = http.put(`${BASE}/api/v1/cart/items/${product.id}`, JSON.stringify({ quantity: 1 }), {
    headers: { ...json, ...auth, 'If-Match': cart.headers.Etag },
    tags: { name: 'PUT carrito' },
  });
  check(put, { 'agregar 200': (r) => r.status === 200 });

  if (__ITER % 5 === 4 && put.status === 200) {
    const order = http.post(
      `${BASE}/api/v1/orders`,
      JSON.stringify({ shippingAddress: { firstName: 'Ana', lastName: 'Carga', emailAddress: 'ana@example.com', addressLine: 'Calle 1' } }),
      { headers: { ...json, ...auth, 'Idempotency-Key': uuid() } },
    );
    check(order, { 'pedido 201': (r) => r.status === 201 });
  }
}

function uuid() {
  return 'xxxxxxxx-xxxx-4xxx-8xxx-xxxxxxxxxxxx'.replace(/x/g, () => Math.floor(Math.random() * 16).toString(16));
}
