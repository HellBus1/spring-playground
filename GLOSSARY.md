# Glossary

Domain and engineering vocabulary for **Spring Playground**. Use these terms consistently across code, tests, ADRs, issues, and articles.

## Repository Concepts

- **Exploration Module**: A self-contained, runnable Spring Boot Maven module in this repo (e.g., `database-exploration`, `garbage-collection-exploration`, `multithreading-exploration`) dedicated to demonstrating one system design topic with a concrete problem, Before/After implementations, measurable benchmarks, and a reproducible README.

## Banking & Pre-Validation Domain

- **Payment Pre-Validation**: The synchronous gatekeeping step executed before a payment or transfer is accepted for settlement. It runs multiple independent checks to decide whether the payment is `APPROVED` or `REJECTED` within an SLA budget.
- **Validation Check**: One independent downstream verification required by Payment Pre-Validation — specifically **Balance Check**, **Daily Limit Check**, **Sanctions / AML Check**, or **Fraud Risk Check**. Each check produces an individual pass/fail outcome and reason so banking audit trails remain complete.
- **SLA Budget**: The maximum wall-clock duration a Payment Pre-Validation request is allowed to spend waiting on downstream Validation Checks before failing fast with HTTP `504 Gateway Timeout` and cancelling in-flight sibling tasks.

## Concurrency & Resilience Concepts

- **Fan-Out**: Dispatching independent Validation Checks concurrently from a single incoming request and aggregating all results once they complete (rather than invoking them serially on the request thread).
- **Bounded Platform Pool**: A dedicated, fixed-capacity `ThreadPoolExecutor` (separate from `ForkJoinPool.commonPool()` and the Tomcat request pool) configured with explicit core/max OS threads, a bounded work queue, and a rejection policy (`AbortPolicy`).
- **Virtual Threads**: Lightweight, JVM-scheduled threads (Java 21+, enhanced in Java 25 with JEP 491 pinning elimination) that unmount from OS carrier threads during blocking I/O, allowing high concurrency without allocating one OS thread per task.
- **Backpressure**: Explicitly rejecting excess work (HTTP `503 Service Unavailable`) when a Bounded Platform Pool's queue or a Bulkhead is saturated, rather than allowing unbounded queueing that causes memory exhaustion and cascading latency collapse.
- **Bulkhead**: A concurrency limit (implemented with a `Semaphore` in the Virtual Threads strategy) that bounds how many concurrent in-flight calls can hit downstream banking dependencies, preventing cheap Virtual Threads from overwhelming downstream systems.
