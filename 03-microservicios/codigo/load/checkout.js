// Carga sobre el checkout completo (saga): mide cuanto tarda el pedido en pasar de PENDING a CONFIRMED.
// Se corre igual con STOCK_TRANSPORT=rest y STOCK_TRANSPORT=grpc para comparar. Un usuario por VU, por debajo del limite de 30 pedidos por minuto.
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend, Rate } from 'k6/metrics';

const BASE = __ENV.BASE_URL || 'http://localhost:8090';
const confirmMs = new Trend('saga_confirm_ms', true);
const confirmed = new Rate('saga_confirmed');
export const options = {
  vus: Number(__ENV.VUS || 8),
  duration: __ENV.DURATION || '45s',
  thresholds: { http_req_failed: ['rate<0.01'], saga_confirmed: ['rate>0.99'], saga_confirm_ms: ['p(95)<8000'] },
};
const json = { 'Content-Type': 'application/json' };
const address = { firstName: 'Ana', lastName: 'Perez', emailAddress: 'ana@example.com', addressLine: 'Calle 1' };
let token;

const uuidv4 = () => 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
  const r = (Math.random() * 16) | 0;
  return (c === 'x' ? r : (r & 0x3) | 0x8).toString(16);
});

function login() {
  const creds = JSON.stringify({ username: 'k6c-' + __VU + '-' + Date.now(), password: 'clave-segura-123' });
  http.post(BASE + '/api/auth/register', creds, { headers: json });
  return http.post(BASE + '/api/auth/login', creds, { headers: json }).json('accessToken');
}

export default function () {
  token = token || login();
  const auth = { Authorization: 'Bearer ' + token };
  const cart = http.get(BASE + '/api/v1/cart', { headers: auth });
  http.put(BASE + '/api/v1/cart/items/' + (1 + (__ITER % 9)), JSON.stringify({ quantity: 1 }), {
    headers: { ...json, ...auth, 'If-Match': cart.headers['Etag'] },
  });
  const started = Date.now();
  const created = http.post(BASE + '/api/v1/orders', JSON.stringify({ shippingAddress: address }), {
    headers: { ...json, ...auth, 'Idempotency-Key': uuidv4() },
  });
  if (!check(created, { 'pedido creado': (r) => r.status === 201 })) return;
  const id = created.json('id');
  let status = 'PENDING';
  for (let i = 0; i < 40 && status === 'PENDING'; i++) {
    sleep(0.1);
    status = http.get(BASE + '/api/v1/orders/' + id, { headers: auth }).json('status');
  }
  confirmMs.add(Date.now() - started);
  confirmed.add(status === 'CONFIRMED');
  sleep(2.2);
}
