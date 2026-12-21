# ADR-0002: Incremental Step-by-Step Design for the `multithreading` Exploration Topic

- **Status**: Accepted
- **Date**: 2026-12-18

## Context

The `multithreading` Exploration Topic (`com.springplayground.multithreading`) is designed for **step-by-step learning** (and a multi-part Medium article series with ByteByteGo-style visual diagrams), rather than building a single large end-to-end system all at once.

Each part must stay small, self-contained (no Docker required yet), and visually prove:
1. **How multithreading works** (observable thread execution & timelines, illustrated with ByteByteGo-style diagrams).
2. **How it affects the system** (measurable latency, thread count, and memory usage comparing non-multithreaded vs. multithreaded requests).

## Decision

Deliver the work incrementally across five small, independent parts (starting from Part 0, completing and verifying one part before moving to the next):

- **Part 0 — Repo Foundation (see ADR-0003)**: Consolidate the repo into a single Spring Boot 4 + Java 25 + Tomcat application under `app/` separated by topic packages (`database`, `gc`, `multithreading`), with H2 PostgreSQL-mode by default and an opt-in `postgres` profile.
- **Part 1 — Sequential vs. Parallel Basics**: Add the `com.springplayground.multithreading` Exploration Topic modeling a banking Payment Pre-Validation with 3 simulated blocking I/O checks (Balance, Daily Limit, Fraud — ~200ms each). Compare `/sequential` (~600ms) vs. `/parallel` (~200ms), returning per-check thread names and start/end offsets in the response, with a ByteByteGo-style timeline diagram and simple latency, thread-count, and JVM memory measurements via Spring Boot Actuator + lightweight load testing.
- **Part 2 — Thread Pool Sizing & Backpressure**: Demonstrate why naive/unbounded concurrency breaks under load (thread & memory spikes, `ForkJoinPool.commonPool()` contention) vs. a dedicated Bounded Platform Pool (`ThreadPoolExecutor` with core/max size, bounded queue, and `AbortPolicy` returning `503`), with diagrams and metrics.
- **Part 3 — Timeouts & Task Cancellation**: Inject a hanging downstream check to show thread exhaustion, then add an SLA Budget timeout (`504`) and sibling task cancellation, with diagrams and recovery metrics.
- **Part 4 — Platform Threads vs. Java 25 Virtual Threads (+ Bulkhead)**: Compare OS platform threads against stable Java 25 `Executors.newVirtualThreadPerTaskExecutor()` (and optional `virtual-server` profile), demonstrating memory/throughput differences and adding a `Semaphore` Bulkhead to protect downstream checks.

### Cross-Cutting Choices

- **In-Process Simulated I/O**: Use configurable simulated blocking I/O (`Thread.sleep`, which properly unmounts virtual threads in Java 25) so experiments stay 100% self-contained without external mock servers or DB connection pools confounding the measurements.
- **Stable Java 25 APIs**: Use `Executors.newVirtualThreadPerTaskExecutor()` + `CompletableFuture` instead of preview `StructuredTaskScope` to avoid `--enable-preview` flags.
- **Self-Contained Benchmarks & Live Observability**: Keep plain-JS k6 scripts inside `app/k6/multithreading/`, expose Tomcat, JVM memory/thread, and histogram-backed validation latency metrics via `/actuator/metrics` and `/actuator/prometheus`, and provide an optional `app/docker-compose.yml` (multi-stage Java 25 `app/Dockerfile`, Prometheus, auto-provisioned Grafana dashboard, and `grafana/k6` runner) so learners can run live visual simulations with zero local `k6` setup while local `./mvnw spring-boot:run` remains supported without Docker.

## Consequences

- **Positive**:
  - Each part is small, fast to build, easy to understand deeply, and maps 1-to-1 to a focused Medium article with clear ByteByteGo-style diagrams.
  - Every concept is isolated: Part 1 proves basic latency & parallelism before Part 2 introduces pool sizing/backpressure, Part 3 introduces timeouts, and Part 4 introduces virtual threads.
  - Reproducing any part works either locally with just JDK 25 (`./mvnw spring-boot:run`) or with one command via `app/docker-compose.yml` (App + Prometheus + pre-built Grafana dashboard + k6 container).
- **Negative / Trade-offs**:
  - Later parts extend the topic package incrementally rather than shipping the entire resilience stack on day one.
  - In-process simulated I/O does not exercise real TCP sockets or HTTP connection pools (noted explicitly as a simplification in the README/articles).
