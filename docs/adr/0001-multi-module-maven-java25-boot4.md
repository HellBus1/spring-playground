# ADR-0001: Multi-Module Maven Layout with Java 25, Spring Boot 4, and Tomcat

- **Status**: Superseded by [ADR-0003](0003-single-app-package-layout.md) (layout superseded; Java 25, Spring Boot 4, and Tomcat decisions remain in effect)
- **Date**: 2026-12-17

## Context

`spring-playground` hosts independent system-design Exploration Modules (`database-exploration`, `garbage-collection-exploration`, and upcoming `multithreading-exploration`, reverse proxy, and Dockerization modules).

Previously, each folder was an isolated Maven project targeting Java 21, Spring Boot 3.4.x, and Undertow. Upgrading to Java 25 and Spring Boot 4 across separate standalone `pom.xml` files creates duplicated dependency management, while collapsing everything into a single Spring Boot application would couple incompatible runtime dependencies (e.g., PostgreSQL/JPA startup requirements and JasperReports heap usage skewing GC and multithreading benchmarks) and complicate upcoming reverse-proxy and cross-module Dockerization experiments.

Additionally, Spring Boot 4 (Spring Framework 7 / Jakarta EE 11) requires Servlet 6.1 and removed `spring-boot-starter-undertow`.

## Decision

1. **Convert the repository to a multi-module Maven build** with a root `pom.xml` inheriting `spring-boot-starter-parent` (`4.0.x`) and setting `<java.version>25</java.version>`, while keeping each Exploration Module as its own runnable Spring Boot sub-module folder.
2. **Upgrade all modules** (`database-exploration`, `garbage-collection-exploration`, and new `multithreading-exploration`) to **Java 25** and **Spring Boot 4** (`spring-boot-starter-webmvc` and modularized starters).
3. **Standardize on embedded Tomcat** across all modules, replacing Undertow.

## Consequences

- **Positive**:
  - Single source of truth in the root `pom.xml` for Java version, Spring Boot parent version, and shared dependency management.
  - Each Exploration Module remains independently runnable with isolated classpaths, JVM flags, and thread pools — preserving clean benchmarks and fitting future reverse-proxy and Dockerization modules.
  - Tomcat provides first-class Servlet 6.1 compatibility, first-class virtual-thread request handling (`spring.threads.virtual.enabled`), and built-in Micrometer thread-pool gauges (`tomcat.threads.busy`, `tomcat.threads.current`, `tomcat.threads.config.max`).
  - Java 25 includes JEP 491 (virtual threads no longer pin carrier threads on `synchronized`), eliminating a major Java 21 virtual-thread caveat.
- **Negative / Trade-offs**:
  - Existing modules (`database-exploration`, `garbage-collection-exploration`) require upfront Spring Boot 4 migration adjustments (removing Undertow, updating starters and any removed APIs).
  - Running a module from the repo root uses multi-module Maven commands (e.g., `./mvnw -pl multithreading-exploration spring-boot:run`) rather than completely independent standalone wrappers.
  - Contributors and CI must have JDK 25 installed.
