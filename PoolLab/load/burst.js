import http from 'k6/http';
import { Counter } from 'k6/metrics';
import { check } from 'k6';

const base = __ENV.BASE || 'http://app:8080';
const mode = __ENV.MODE;
if (!['broken', 'fixed'].includes(mode)) throw Error('Set MODE to broken or fixed');
const rejected = new Counter('db_rejections');
const paid = new Counter('orders_paid');
export const options = {
  scenarios: {
    burst: { executor: 'per-vu-iterations', vus: 12, iterations: 1, maxDuration: '20s' },
    observer: { executor: 'shared-iterations', vus: 1, iterations: 1, startTime: '300ms', exec: 'observe' }
  },
  thresholds: {
    checks: ['rate==1'],
    db_rejections: [mode === 'broken' ? 'count>0' : 'count==0'],
    orders_paid: [mode === 'broken' ? 'count>0' : 'count==12']
  }
};
export function setup() {
  if (http.get(base + '/actuator/health').status !== 200) throw Error('App not ready');
  if (http.post(base + '/orders/fixed').status !== 200) throw Error('Warmup failed. Check payment and DB.');
}
export function observe() {
  const pool = http.get(base + '/pool');
  console.log('During payment ' + pool.body);
}
export default function () {
  const res = http.post(base + '/orders/' + mode);
  const ok = res.status === 200 && res.body.includes('PAID');
  const busy = res.status === 503 && res.body.includes('DB_TRANSACTION_UNAVAILABLE');
  rejected.add(busy ? 1 : 0);
  paid.add(ok ? 1 : 0);
  check(res, { 'expected outcome': () => ok || (mode === 'broken' && busy) });
}
