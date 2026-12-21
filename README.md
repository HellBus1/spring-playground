# Spring Playground

A hands-on repository for exploring software engineering and system design best practices in a banking/financial-service context using **Java 25** and **Spring Boot 4**.

## Repository Layout

All runnable Java code and Maven files live cleanly inside `app/`, separated by topic package so docs and tooling stay out of the way:

```text
spring-playground/
├── app/                              # Single Spring Boot 4 + Java 25 application
│   ├── pom.xml                       # Single Maven configuration & ./mvnw wrapper
│   └── src/
│       ├── main/java/com/springplayground/
│       │   ├── SpringPlaygroundApplication.java
│       │   ├── database/             # Transactions, locking, and isolation levels
│       │   ├── gc/                   # JVM GC allocation & JasperReports PDF demos
│       │   └── multithreading/       # Payment Pre-Validation concurrency labs
│       └── test/java/com/springplayground/
├── docs/                             # ADRs, reference schemas, diagrams, and agent docs
├── GLOSSARY.md                       # Shared domain vocabulary
└── README.md
```

## Topics

- **`database`** (`com.springplayground.database`): Banking account transfers demonstrating race conditions, optimistic/pessimistic locking, deadlock prevention, and transaction isolation levels. Reference SQL: [docs/database/table_schema.sql](docs/database/table_schema.sql).
- **`gc`** (`com.springplayground.gc`): Memory-allocation and PDF generation endpoints for comparing JVM garbage collectors. Medium article: **[Choosing a Garbage Collector in Spring Boot Effectively for Maximum Performance to Prevent Downtime](https://medium.com/@syubbanfakhriya/choosing-a-garbage-collector-in-spring-boot-effectively-for-maximum-performance-to-prevent-downtime-3836a49a4e08)**.
- **`multithreading`** (`com.springplayground.multithreading`): Step-by-step Payment Pre-Validation concurrency labs.
  - [Part 1: Sequential vs. Parallel Basics](docs/multithreading/part-1-sequential-vs-parallel.md) *(live — ByteByteGo-style diagrams, Actuator metrics, and plain-JS k6 script)*

## How to Run

### Option 1: Docker + Live Grafana Dashboard (Zero Local JDK/k6 Setup)

```bash
cd app
docker compose up -d --build
# Open Grafana dashboard at http://localhost:3000, then run Part 1 simulation:
docker compose run --rm k6 run /scripts/part1-compare-simulation.js
```

### Option 2: Run Locally (Requires JDK 25)

Runs out of the box with an in-memory PostgreSQL-compatible H2 database (no Docker or PostgreSQL needed):

```bash
cd app
./mvnw test
./mvnw spring-boot:run
```

Actuator endpoints available once running on `http://localhost:8080`:
- `/actuator/health`
- `/actuator/metrics` (including `tomcat.threads.current`, `jvm.threads.live`, `jvm.memory.used`)
- `/actuator/prometheus`

### Optional: Run with Real PostgreSQL

For real PostgreSQL locking/isolation experiments:

```bash
docker run --name spring-playground-database \
  -e POSTGRES_USER=monitoring1 \
  -e POSTGRES_PASSWORD=passw0rd \
  -e POSTGRES_DB=database-exploration \
  -p 5432:5432 \
  -d postgres:15.13-bullseye

cd app
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```
