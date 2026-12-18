// Mismo dato por cuatro caminos: producto por producto, por ids, GraphQL y detalle compuesto del BFF.
// STRATEGY=rest-n | by-ids | graphql | detail | top-sold (detail requiere ORDER_ID; top-sold lee el read model de ventas).
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8090';
const STRATEGY = __ENV.STRATEGY || 'by-ids';
const IDS = [1, 2, 3, 4, 5, 6, 7, 8, 9];
export const options = {
  vus: Number(__ENV.VUS || 10),
  duration: __ENV.DURATION || '30s',
  thresholds: { http_req_failed: ['rate<0.01'], http_req_duration: ['p(95)<' + (__ENV.P95_MS || 2000)] },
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
  let ok = true;
  if (STRATEGY === 'rest-n') {
    ok = IDS.every((id) => http.get(BASE + '/api/v1/products/' + id, { headers: auth, tags: { name: 'rest-n' } }).status === 200);
  } else if (STRATEGY === 'by-ids') {
    ok = http.get(BASE + '/api/v1/products/by-ids?ids=' + IDS.join(','), { headers: auth, tags: { name: 'by-ids' } }).status === 200;
  } else if (STRATEGY === 'graphql') {
    const q = '{ products(size: 9) { content { id name price imageUrl } } }';
    ok = http.post(BASE + '/graphql', JSON.stringify({ query: q }), { headers: { ...json, ...auth }, tags: { name: 'graphql' } }).status === 200;
  } else if (STRATEGY === 'top-sold') {
    ok = http.get(BASE + '/api/v1/products/top-sold?limit=5', { headers: auth, tags: { name: 'top-sold' } }).status === 200;
  } else if (STRATEGY === 'detail') {
    ok = http.get(BASE + '/api/v1/orders/' + __ENV.ORDER_ID + '/detail', { headers: auth, tags: { name: 'detail' } }).status === 200;
  }
  check(ok, { 'lectura ok': (v) => v });
  sleep(0.1);
}
