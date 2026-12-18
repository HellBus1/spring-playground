# ADR-0003: Single Spring Boot Application in `app/` Separated by Topic Packages

- **Status**: Accepted (supersedes the multi-module Maven layout in [ADR-0001](0001-multi-module-maven-java25-boot4.md))
- **Date**: 2026-12-18

## Context

After implementing the multi-module Maven structure from ADR-0001, the repository root became cluttered with agent files (`.agents/`, `AGENTS.md`, `GLOSSARY.md`, `skills-lock.json`) mixed alongside Maven root files (`pom.xml`, `mvnw`, `.mvn/`) and multiple sub-project directories each repeating their own build files and deep `src/main/java/...` trees.

For a solo learning and technical-writing repository focused on small, step-by-step experiments, navigating across multiple Maven modules added friction without delivering enough isolation benefit to justify the overhead.

## Decision

1. **Consolidate into a single Spring Boot 4 + Java 25 + embedded Tomcat application under `app/`** with one `pom.xml`, one `./mvnw`, and one `SpringPlaygroundApplication` entry point.
2. **Separate each Exploration Topic by top-level package** under `com.springplayground`:
   - `com.springplayground.database` (account, transfer, isolation experiments)
   - `com.springplayground.gc` (memory allocation & PDF report GC experiments)
   - `com.springplayground.multithreading` (upcoming Payment Pre-Validation Parts 1–4)
3. **Keep agentic and documentation files cleanly outside `app/`** at the repo root (`.agents/`, `AGENTS.md`, `GLOSSARY.md`, `docs/`) while all Java source, Maven files, and plain-JS k6 scripts (`app/k6/`) live inside `app/`.
4. **Use H2 in PostgreSQL compatibility mode by default** in `app/src/main/resources/application.yml` so `cd app && ./mvnw spring-boot:run` and `./mvnw test` work immediately with zero Docker or PostgreSQL prerequisites, and provide an opt-in `postgres` Spring profile (`application-postgres.yml`) for real PostgreSQL locking/isolation experiments.

## Consequences

- **Positive**:
  - Clean separation between agent/doc files at the repo root and runnable project code inside `app/`.
  - Much faster navigation: one `pom.xml`, flat topic packages, and shared Spring TestContext caching across test classes.
  - Zero startup friction for learners reproducing any topic (`cd app && ./mvnw spring-boot:run`).
  - Upcoming **Reverse Proxy** and **Dockerization** topics remain clean: run multiple instances of `app` behind Nginx and package one lean multi-stage `Dockerfile` for `app/`.
- **Negative / Trade-offs**:
  - All topics share one classpath (including JPA/H2 and JasperReports), adding minor Metaspace overhead (~1–2 MB) compared to fully isolated JARs — acceptable for learning benchmarks when JVM flags and Tomcat pool settings are configured per experiment.
  - Legacy Corretto 23 GC Docker/Prometheus files (`Dockerfile`, `docker-compose.yml`, `config/prometheus.yml`) were removed as part of consolidation and will be replaced by a unified container setup during the dedicated Dockerization topic.
  - Existing GitHub issues `#5` and `#8`–`#11` created under ADR-0001 need comments noting that new topics live as packages inside `app/` rather than separate Maven modules.
