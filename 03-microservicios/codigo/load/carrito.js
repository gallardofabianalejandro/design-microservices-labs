// Carga sobre agregar al carrito: cada PUT hace una consulta HTTP del monolito a catalog-service.
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8090';
export const options = {
  vus: Number(__ENV.VUS || 20),
  duration: __ENV.DURATION || '30s',
  thresholds: { http_req_failed: ['rate<0.01'], 'http_req_duration{name:put}': ['p(95)<400'] },
};
const json = { 'Content-Type': 'application/json' };
let token;

function login() {
  const creds = JSON.stringify({ username: 'k6-' + __VU + '-' + Date.now(), password: 'clave-segura-123' });
  http.post(BASE + '/api/auth/register', creds, { headers: json });
  return http.post(BASE + '/api/auth/login', creds, { headers: json }).json('accessToken');
}

export default function () {
  token = token || login();
  const auth = { Authorization: 'Bearer ' + token };
  const cart = http.get(BASE + '/api/v1/cart', { headers: auth, tags: { name: 'get' } });
  const res = http.put(BASE + '/api/v1/cart/items/' + (1 + (__ITER % 9)), JSON.stringify({ quantity: 1 + (__ITER % 3) }), {
    headers: { ...json, ...auth, 'If-Match': cart.headers['Etag'] },
    tags: { name: 'put' },
  });
  check(res, { 'agregado': (r) => r.status === 200 });
  sleep(0.1);
}
