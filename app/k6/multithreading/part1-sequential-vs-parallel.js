import http from 'k6/http';
import { check } from 'k6';
import { Trend } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const STRATEGY = __ENV.STRATEGY || 'sequential'; // 'sequential' or 'parallel'
const VUS = Number(__ENV.VUS || 2); // Keep VUS * 3 <= (CPU cores - 1) for Part 1 commonPool baseline
const DURATION = __ENV.DURATION || '20s';

const serverValidationDuration = new Trend('server_validation_duration_ms', true);

export const options = {
  vus: VUS,
  duration: DURATION,
  thresholds: {
    http_req_failed: ['rate<0.01'],
  },
};

function readMetric(metricName) {
  const res = http.get(`${BASE_URL}/actuator/metrics/${metricName}`);
  if (res.status !== 200) {
    return null;
  }
  const body = res.json();
  return body.measurements && body.measurements.length > 0
    ? body.measurements[0].value
    : null;
}

function captureSnapshot(label) {
  const liveThreads = readMetric('jvm.threads.live');
  const memoryBytes = readMetric('jvm.memory.used');
  const tomcatThreads = readMetric('tomcat.threads.current');
  const memoryMb = memoryBytes !== null ? (memoryBytes / (1024 * 1024)).toFixed(1) : 'n/a';

  console.log(
    `[${STRATEGY} | ${label}] jvm.threads.live=${liveThreads} | tomcat.threads.current=${tomcatThreads} | jvm.memory.used=${memoryMb} MB`
  );
  return { liveThreads, tomcatThreads, memoryMb };
}

export function setup() {
  return captureSnapshot('before');
}

export default function () {
  const payload = JSON.stringify({
    paymentId: `PAY-${__VU}-${__ITER}`,
    sourceAccount: 'ACC-001',
    destinationAccount: 'ACC-002',
    amount: 500.0,
  });

  const res = http.post(
    `${BASE_URL}/api/v1/payments/validate/${STRATEGY}`,
    payload,
    { headers: { 'Content-Type': 'application/json' } }
  );

  const ok = check(res, {
    'status is 200': (r) => r.status === 200,
    'decision is APPROVED': (r) => r.status === 200 && r.json('decision') === 'APPROVED',
    'all 3 checks returned': (r) => r.status === 200 && r.json('checks').length === 3,
  });

  if (ok) {
    serverValidationDuration.add(res.json('totalDurationMs'));
  }
}

export function teardown() {
  captureSnapshot('after');
}
