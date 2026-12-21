# Multithreading — Part 1: Sequential vs. Parallel Basics

## The Problem (Banking Context)

Before a bank accepts a transfer for settlement, it runs **Payment Pre-Validation** across three independent downstream checks:

1. **Balance Check** (~200 ms) — verifies the sender has sufficient funds
2. **Daily Limit Check** (~200 ms) — verifies the transfer stays within the daily limit
3. **Fraud Risk Check** (~200 ms) — screens sender/recipient accounts and amount thresholds

Because all three checks are **independent I/O waits**, running them one after another on the incoming Tomcat request thread forces the customer to wait for the **sum** of all three checks (~600 ms) while the CPU sits mostly idle.

---

## How Multithreading Changes Execution (ByteByteGo-Style View)

### Architecture Comparison

```mermaid
flowchart LR
    subgraph Before["Before: Sequential (1 Request Thread)"]
        C1["Client"] --> T1["Tomcat Thread<br/>(http-nio-exec-1)"]
        T1 --> B1["1. Balance (~200ms)"]
        B1 --> L1["2. Daily Limit (~200ms)"]
        L1 --> F1["3. Fraud (~200ms)"]
        F1 --> R1["Response (~600ms)"]
    end

    subgraph After["After: Parallel Fan-Out (CompletableFuture)"]
        C2["Client"] --> T2["Tomcat Thread<br/>(dispatches & waits)"]
        T2 --> W1["Worker 1: Balance (~200ms)"]
        T2 --> W2["Worker 2: Daily Limit (~200ms)"]
        T2 --> W3["Worker 3: Fraud (~200ms)"]
        W1 --> J["Join & Aggregate"]
        W2 --> J
        W3 --> J
        J --> R2["Response (~200ms)"]
    end
```

### Thread Timeline (Wall-Clock Proof)

```text
BEFORE — Sequential (1 Tomcat thread, ~600 ms total)
http-nio-8080-exec-1 | [=== Balance 200ms ===][=== Daily Limit 200ms ===][=== Fraud 200ms ===] | 600 ms
                     0ms                     200ms                      400ms                600ms

AFTER — Parallel Fan-Out (3 worker threads running simultaneously, ~200 ms total)
ForkJoinPool-worker-1 | [=== Balance 200ms ===]     |
ForkJoinPool-worker-2 | [=== Daily Limit 200ms ===] | -> Join -> Response (~200 ms)
ForkJoinPool-worker-3 | [=== Fraud 200ms ===]       |
                      0ms                         200ms
```

### Sequence Flow

```mermaid
sequenceDiagram
    participant Client
    participant Tomcat as Tomcat Thread
    participant W1 as Worker 1
    participant W2 as Worker 2
    participant W3 as Worker 3

    Client->>Tomcat: POST /api/v1/payments/validate/parallel
    par Fan-Out all 3 Validation Checks
        Tomcat->>W1: Balance Check (~200ms)
        Tomcat->>W2: Daily Limit Check (~200ms)
        Tomcat->>W3: Fraud Check (~200ms)
    end
    W1-->>Tomcat: PASSED
    W2-->>Tomcat: PASSED
    W3-->>Tomcat: PASSED
    Tomcat-->>Client: 200 OK (~200ms total)
```

### Local Simulation & Observability Architecture (Docker + Grafana)

```mermaid
flowchart LR
    K6["k6 Container<br/>(part1-compare-simulation.js)"] -->|POST /sequential & /parallel| App["Spring Boot 4 App<br/>(Java 25 + Tomcat :8080)"]
    Prom["Prometheus (:9090)"] -->|scrapes /actuator/prometheus every 2s| App
    Graf["Grafana (:3000)<br/>Pre-built Part 1 Dashboard"] -->|PromQL queries| Prom
```

---

## Option A (Recommended): Run with Docker + Live Grafana Dashboard

No local JDK 25 or `k6` install required — Docker runs the app, Prometheus, an auto-provisioned Grafana dashboard, and the k6 load generator.

### 1. Start the Stack

```bash
cd app
docker compose up -d --build
```

Once healthy:
- **Spring Boot App**: http://localhost:8080/actuator/health
- **Grafana Dashboard** *(opens directly to **Multithreading Part 1 — Sequential vs Parallel**, no login needed; `admin`/`admin` to edit)*: http://localhost:3000
- **Prometheus**: http://localhost:9090

### 2. Run the One-Command Back-to-Back Simulation

Keep Grafana open at http://localhost:3000 (auto-refreshes every 2s), then run:

```bash
cd app
docker compose run --rm k6 run /scripts/part1-compare-simulation.js
```

What happens over the next ~65 seconds:
1. **Phase 1 (`0s → 30s`) — Sequential** (`VUS=2`): Latency sits flat around **~620 ms**, throughput ~3.2 req/s.
2. **Pause (`30s → 35s`)**: Clean 5-second visual gap on the Grafana timeline.
3. **Phase 2 (`35s → 65s`) — Parallel Fan-Out** (`VUS=2`): Latency drops to **~210 ms** (~3x faster), throughput jumps ~3x (~9 req/s), and **JVM Live Threads** ticks up as `ForkJoinPool` workers spin up while **Process CPU** stays low (proving the workload is I/O-bound).

You can also customize the simulation parameters:

```bash
docker compose run --rm -e VUS=2 -e PHASE_SECONDS=45 k6 run /scripts/part1-compare-simulation.js
```

Or run a single strategy at a time (including printing before/after Actuator snapshots):

```bash
docker compose run --rm -e STRATEGY=sequential -e VUS=2 -e DURATION=20s k6 run /scripts/part1-sequential-vs-parallel.js
docker compose run --rm -e STRATEGY=parallel   -e VUS=2 -e DURATION=20s k6 run /scripts/part1-sequential-vs-parallel.js
```

### 3. Tear Down

```bash
cd app
docker compose down
```

---

## Option B: Run Locally Without Docker (JDK 25)

### 1. Start the Application

```bash
cd app
./mvnw spring-boot:run
```

*(If your default `java` is not JDK 25, prefix with `JAVA_HOME=/path/to/jdk-25`.)*

### 2. Prove Multithreading Works with `curl`

Run the **Before (Sequential)** endpoint:

```bash
curl -s -X POST http://localhost:8080/api/v1/payments/validate/sequential \
  -H "Content-Type: application/json" \
  -d '{
    "paymentId": "PAY-1001",
    "sourceAccount": "ACC-001",
    "destinationAccount": "ACC-002",
    "amount": 500.00
  }' | jq
```

Look at `threadName`, `startOffsetMs`, `endOffsetMs`, and `totalDurationMs`:
- Every check runs on the **same Tomcat thread** (`http-nio-8080-exec-*`).
- Offsets run back-to-back (`0→205`, `205→412`, `412→620`), totaling **~600+ ms**.

Now run the **After (Parallel Fan-Out)** endpoint:

```bash
curl -s -X POST http://localhost:8080/api/v1/payments/validate/parallel \
  -H "Content-Type: application/json" \
  -d '{
    "paymentId": "PAY-1001",
    "sourceAccount": "ACC-001",
    "destinationAccount": "ACC-002",
    "amount": 500.00
  }' | jq
```

Look at the difference:
- Each check runs on a **distinct worker thread** (`ForkJoinPool.commonPool-worker-*`).
- All three checks start at `startOffsetMs ≈ 0` and overlap in time, totaling **~200–220 ms** (~3x faster!).

#### Test Business-Rule Rejection Aggregation

```bash
curl -s -X POST http://localhost:8080/api/v1/payments/validate/parallel \
  -H "Content-Type: application/json" \
  -d '{
    "paymentId": "PAY-REJECT",
    "sourceAccount": "FRAUD-999",
    "destinationAccount": "ACC-002",
    "amount": 15000.00
  }' | jq
```

Returns `decision: "REJECTED"` with all 3 individual check failure reasons preserved for auditability.

### 3. Inspect System Resource Impact via Actuator

```bash
# Per-strategy latency timer
curl -s "http://localhost:8080/actuator/metrics/payment.validation.duration?tag=strategy:sequential" | jq
curl -s "http://localhost:8080/actuator/metrics/payment.validation.duration?tag=strategy:parallel" | jq

# Thread and memory usage
curl -s http://localhost:8080/actuator/metrics/jvm.threads.live | jq
curl -s http://localhost:8080/actuator/metrics/tomcat.threads.current | jq
curl -s http://localhost:8080/actuator/metrics/jvm.memory.used | jq

# Raw Prometheus scrape format (including histogram buckets)
curl -s http://localhost:8080/actuator/prometheus | grep -E "payment_validation_duration|tomcat_threads_current|jvm_threads_live"
```

---

## Benchmark Results Template (For Your Article)

| Metric | Sequential (`/sequential`, `VUS=2`) | Parallel (`/parallel`, `VUS=2`) | Delta / Observation |
| --- | --- | --- | --- |
| Throughput (`req/s`) | _e.g. ~3.2 req/s_ | _e.g. ~9.0 req/s_ | _~2.8x higher_ |
| Latency avg | _~630 ms_ | _~220 ms_ | _~65% faster_ |
| Latency p50 | | | |
| Latency p95 | | | _Visible live on Grafana Panel 1_ |
| `jvm.threads.live` (before → after) | | | _Worker threads spin up (OS native thread stacks `-Xss` live off-heap outside `jvm.memory.used`)_ |
| `tomcat.threads.current` / `busy` | | | _Visible live on Grafana Panel 4_ |
| `jvm.memory.used` (Heap / Non-Heap) | | | _Visible live on Grafana Panel 5_ |
| `process_cpu_usage` | | | _Stays low — confirms I/O-bound wait_ |

---

## What's Next (Part 2 Preview — Try `VUS=10`!)

Part 1 uses `CompletableFuture.supplyAsync(...)` without a custom executor — which silently runs blocking I/O on the shared **`ForkJoinPool.commonPool()`** (sized to `CPU cores - 1`).

Try bumping concurrency in the Docker simulation right now and watch Grafana:

```bash
cd app
docker compose run --rm -e VUS=10 -e PHASE_SECONDS=30 k6 run /scripts/part1-compare-simulation.js
```

At `VUS=10`, `/parallel` forces **30 concurrent blocking checks** through just `cores - 1` workers — so `/parallel` can actually become **slower** than `/sequential`! In **Part 2**, we'll diagnose that trap and fix it with a dedicated **Bounded Platform Pool** (`ThreadPoolExecutor`) and explicit **Backpressure** (`503`).
