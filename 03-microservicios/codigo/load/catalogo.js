// Solo comprueba que el borde no degrada el listado del catalogo (la meta numerica real llega en la etapa 2).
import http from 'k6/http';
import { check, fail, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8090';
const json = { 'Content-Type': 'application/json' };

export const options = {
  vus: Number(__ENV.VUS || 20),
  duration: __ENV.DURATION || '30s',
  summaryTrendStats: ['med', 'p(95)', 'max'],
  thresholds: { http_req_failed: ['rate<0.01'], http_req_duration: ['p(95)<500'] },
};

export function setup() {
  const body = JSON.stringify({ username: `k6-${Date.now()}`, password: 'carga-local-123' });
  http.post(`${BASE}/api/auth/register`, body, { headers: json });
  const login = http.post(`${BASE}/api/auth/login`, body, { headers: json });
  if (login.status !== 200) fail(`login ${login.status}`);
  return { token: login.json('accessToken') };
}

export default function (data) {
  const res = http.get(`${BASE}/api/v1/products`, { headers: { Authorization: `Bearer ${data.token}` } });
  check(res, { 'catalogo 200': (r) => r.status === 200 });
  sleep(0.1);
}
