# EH-001 implementation plan

Delivered on `main` as the initial commit | Plan date: 2026-12-09 | Owner-approved JVM baseline: Java 25 LTS ([ADR-005](../adr/0005-java-25-baseline.md))

## Layout

```
settings.gradle.kts        one build; `include("backend")` now, `worker` later (EH-004)
build.gradle.kts           root: shared formatting (Spotless/ktlint) only
gradle/libs.versions.toml  every plugin/library version in one place
gradle/wrapper/            Gradle 9.3.0, distribution SHA-256 pinned
backend/                   Spring Boot application (package root dev.energyhub)
compose.yaml               PostgreSQL for local development, loopback only
scripts/init-local-env.sh  generates the ignored .env with a random DB password
.gitlab-ci.yml             wrapper-based Docker-free `verify` job (format check + `:backend:test`)
```

## Decisions

| Area | Decision | Why |
|---|---|---|
| Toolchain | JDK 25 via Gradle daemon JVM criteria and Kotlin `jvmToolchain(25)`; no `JAVA_HOME` or shell edits | Builds on any machine with JDK 25 regardless of the default `java` |
| Version set | Boot 4.1.3 BOM drives Kotlin 2.3.21, Flyway 12.4.0, PostgreSQL JDBC 42.7.14, Testcontainers 2.0.5, JUnit 6.0.3; Gradle 9.3.0 is the newest release inside Kotlin 2.3.21's documented range; Modulith 2.1.3 is built against Boot 4.1.3 | One tested set; no overrides of managed versions. Details and sources: [TECH_STACK](../architecture/TECH_STACK.md) |
| Modules | Package root `dev.energyhub`; each direct sub-package is a Spring Modulith module. No application module exists yet; `metering` arrives in EH-002 | No empty scaffolding for future modules |
| Boundary checks | `ApplicationModules.of(EnergyHubApplication::class).verify()` on real code, plus fixtures under a separate root (`archfixtures`) that contain a forbidden internal access and a cycle; tests assert verification rejects them with the specific violation | Real code is currently trivially valid, so the fixtures are what proves the check can fail |
| Database | PostgreSQL 18.7 (alpine) pinned by digest; Flyway with `flyway-database-postgresql`; JDBC only (no JPA before EH-002); `V1` creates the `metering` schema and no tables | Schema-per-module ownership follows ADR-002. V1 is permanent history, so it contains only that decision |
| Config | `application.yaml` reads `ENERGYHUB_DB_*` placeholders, password has no default; optional `.env` import for local runs; Compose reads the same `.env` | One local secrets file, ignored by Git; missing placeholders surface as a database authentication failure rather than a configuration error |
| Actuator | Only `health` exposed, no details, probes enabled | No information disclosure before authentication exists (EH-006) |
| Tests | `test` suite: no Docker (architecture). `integrationTest` suite: Testcontainers, real HTTP health call, Flyway history assertions, endpoint-exposure checks. `check` runs both | Fast local feedback and a clear Docker boundary |
| Static checks | Spotless + ktlint (format and lint), Kotlin warnings as errors, dependency locking | detekt has no stable release for Kotlin 2.3 (latest stable 1.23.8 targets Kotlin 2.0), so it is deferred, not skipped silently |
| Image | Multi-stage Dockerfile, non-root runtime on the Temurin 25 JRE, digests pinned | Required by the container build/startup check |
| CI | One `verify` job on the pinned Temurin 25 JDK image running `spotlessCheck` and `:backend:test`; no Docker-in-Docker | Owner decision 2026-12-09: avoid privileged runners (AGENTS.md). Integration tests stay local-only |

## Security

Loopback-only host port mapping, required DB password, `.env` ignored, non-root container, no actuator internals, no real data, no cloud access. CI is Docker-free by owner decision, so no privileged runner is needed. Integration tests are not covered by CI.

## Acceptance mapping

Each EH-001 acceptance criterion maps to a command in the verification evidence of [EH-001](EH-001.md). A criterion is checked only with a recorded command and result.

## Status rule

Historical plan: EH-001 is now DONE; see EH-001.md for actual evidence and review status.
