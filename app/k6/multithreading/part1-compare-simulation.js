import http from 'k6/http';
import { check } from 'k6';
import { Counter, Trend } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const VUS = Number(__ENV.VUS || 2);
const PHASE_SECONDS = Number(__ENV.PHASE_SECONDS || 30);
const GAP_SECONDS = Number(__ENV.GAP_SECONDS || 5);

const sequentialDuration = new Trend('sequential_duration_ms', true);
const parallelDuration = new Trend('parallel_duration_ms', true);
const sequentialRequests = new Counter('sequential_requests');
const parallelRequests = new Counter('parallel_requests');

export const options = {
  scenarios: {
    phase1_sequential: {
      executor: 'constant-vus',
      exec: 'runSequential',
      vus: VUS,
      duration: `${PHASE_SECONDS}s`,
      startTime: '0s',
      tags: { strategy: 'sequential' },
    },
    phase2_parallel: {
      executor: 'constant-vus',
      exec: 'runParallel',
      vus: VUS,
      duration: `${PHASE_SECONDS}s`,
      startTime: `${PHASE_SECONDS + GAP_SECONDS}s`,
      tags: { strategy: 'parallel' },
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
  },
};

function invokeValidation(strategy, durationMetric, countMetric) {
  const payload = JSON.stringify({
    paymentId: `SIM-${strategy}-${__VU}-${__ITER}`,
    sourceAccount: 'ACC-001',
    destinationAccount: 'ACC-002',
    amount: 500.0,
  });

  const res = http.post(
    `${BASE_URL}/api/v1/payments/validate/${strategy}`,
    payload,
    { headers: { 'Content-Type': 'application/json' } }
  );

  const ok = check(res, {
    [`${strategy}: status is 200`]: (r) => r.status === 200,
    [`${strategy}: decision is APPROVED`]: (r) => r.status === 200 && r.json('decision') === 'APPROVED',
  });

  if (ok) {
    durationMetric.add(res.json('totalDurationMs'));
    countMetric.add(1);
  }
}

export function runSequential() {
  invokeValidation('sequential', sequentialDuration, sequentialRequests);
}

export function runParallel() {
  invokeValidation('parallel', parallelDuration, parallelRequests);
}

export function handleSummary(data) {
  const seq = data.metrics.sequential_duration_ms ? data.metrics.sequential_duration_ms.values : {};
  const par = data.metrics.parallel_duration_ms ? data.metrics.parallel_duration_ms.values : {};
  const seqCount = data.metrics.sequential_requests ? data.metrics.sequential_requests.values.count : 0;
  const parCount = data.metrics.parallel_requests ? data.metrics.parallel_requests.values.count : 0;

  const fmt = (v) => (typeof v === 'number' ? v.toFixed(1) : 'n/a');
  const seqRps = (seqCount / PHASE_SECONDS).toFixed(2);
  const parRps = (parCount / PHASE_SECONDS).toFixed(2);
  const speedup = seq.avg && par.avg ? (seq.avg / par.avg).toFixed(2) : 'n/a';

  const summary = [
    '',
    '====================================================================',
    `  Part 1 Back-to-Back Simulation (${VUS} VUs x ${PHASE_SECONDS}s per phase)`,
    '====================================================================',
    `  Metric       | Sequential        | Parallel          | Note`,
    '  -------------|-------------------|-------------------|------------------',
    `  Requests     | ${String(seqCount).padEnd(17)} | ${String(parCount).padEnd(17)} | ${seqRps} vs ${parRps} req/s`,
    `  Avg Latency  | ${(fmt(seq.avg) + ' ms').padEnd(17)} | ${(fmt(par.avg) + ' ms').padEnd(17)} | ${speedup}x faster`,
    `  p50 Latency  | ${(fmt(seq.med) + ' ms').padEnd(17)} | ${(fmt(par.med) + ' ms').padEnd(17)} |`,
    `  p95 Latency  | ${(fmt(seq['p(95)']) + ' ms').padEnd(17)} | ${(fmt(par['p(95)']) + ' ms').padEnd(17)} |`,
    '====================================================================',
    '  Open Grafana at http://localhost:3000 to view both phases live!',
    '====================================================================',
    '',
  ].join('\n');

  return { stdout: summary };
}
