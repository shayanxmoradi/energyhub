# Technology stack and selection rationale

Do not interpret the target list as installed or mastered. The table below is the design direction; the next section records what EH-001 actually selected and verified. The JVM baseline is Java 25 LTS (Eclipse Temurin), approved by the owner on 2026-12-09 — see [ADR-005](../adr/0005-java-25-baseline.md); it supersedes the earlier "prefer Java 21" wording. No unsupported or preview releases just to be current.

| Area | Selected direction | When / alternatives |
|---|---|---|
| Runtime | Kotlin, Spring Boot MVC, Gradle Kotlin DSL | v0.1; Java familiarity transfers; avoid WebFlux with blocking JPA; use coroutines only for justified I/O with appropriate libraries |
| Boundaries | Spring Modulith, pragmatic ports/adapters | v0.1; package by feature; no mandatory layer for every trivial class |
| Data | PostgreSQL, Spring Data JPA, Flyway | v0.1; explicit transactions and constraints; RDS in cloud |
| API | REST, OpenAPI; GraphQL read queries | v0.1/v0.3; versioned JSON event schema v0.2; AsyncAPI documentation later if useful |
| Messaging | SQS Standard + DLQ; ElasticMQ or verified local equivalent | v0.2; verify semantic gaps on real AWS; Kafka local comparison later, not dual brokers in MVP |
| Auth | Spring Security resource server, Keycloak local | v0.3 before external exposure; Cognito as optional AWS OIDC provider after eligibility/cost check; never implement own identity provider |
| CI | GitLab CI/CD, Gradle wrapper, Docker images | v0.1 build; quality gates v0.3; ID-token/OIDC federation for approved cloud job later |
| Infra | OpenTofu, versioned provider lock | v0.3 plan; v0.5 apply only after approval; Terraform comparison only |
| Compute | ECS Fargate + ECR; EC2/Compose fallback | v0.5; cost/feature/network decision pending account preflight |
| Cloud data/network | RDS, SQS, IAM, VPC, CloudWatch | v0.5; no NAT gateway or public DB by default; S3 only if justified (e.g. secured remote state) |
| Testing | JUnit, MockK, Testcontainers, WireMock | integration tests early; k6 load tests later; use compatible JUnit version verified at bootstrap |
| Observability | Actuator, Micrometer, structured logs; Prometheus/Grafana; OpenTelemetry + Jaeger or Tempo | basic health/logs early; metrics and tracing incrementally; cloud monitoring with CloudWatch |
| UI | Minimal React + TypeScript | v0.3; no complex design system or premature state-management library |
| AI tools | Codex, Claude Code, Antigravity; optional approved MCP | from start; no paid runtime LLM dependency; store shared context in Git |
| Optional labs | Kafka, local kind/minikube, Valkey/Redis, security/load tools | only after core is green; justify production-like use separately |

## Selected versions (EH-001, selected 2026-12-09)

Versions live in `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`, `compose.yaml`, `backend/Dockerfile` and `.gitlab-ci.yml`; dependency lockfiles pin the resolved graph. Libraries marked "BOM" are managed by the Spring Boot or Testcontainers BOM and are intentionally not overridden.

| Component | Version | Source of the choice |
|---|---|---|
| JDK | Eclipse Temurin 25.0.5.1+2 (LTS) | Owner decision, [ADR-005](../adr/0005-java-25-baseline.md); Boot 4.1.3 supports Java 17 to 27 |
| Gradle (wrapper, SHA-256 pinned) | 9.3.0 | Upper bound of the Kotlin plugin 2.3.21 documented range (7.6.3–9.3.0); 9.3.1 is outside it |
| Kotlin | 2.3.21 | Managed by Boot 4.1.3 BOM |
| Spring Boot | 4.1.3 | OSS support until 2027-07-31 (spring.io API); 4.2.0 is nine days old, 4.0.x ends 2026-12-31 |
| Spring Framework | 7.0.11 | BOM |
| Spring Modulith | 2.1.3 | Built against Boot 4.1.3 (its POM) and ArchUnit 1.4.2 |
| Flyway (+ `flyway-database-postgresql`) | 12.4.0 | BOM; Central's 13.x is newer than Boot 4.1 manages |
| Spring Data JPA / Hibernate | 4.1.3 / 7.4.15.Final | BOM (`spring-boot-starter-data-jpa`); `ddl-auto=validate`, open-in-view off |
| springdoc-openapi (`starter-webmvc-api`, no Swagger UI) | 3.1.1 | Not BOM-managed; built against Boot 4.1.0 and verified by running on 4.1.3. It brings swagger-core 2.2.55 and raised the Jackson 2 BOM to 2.22.1 (BOM: 2.21.8; `jackson-annotations` is shared with Jackson 3). Application mapper stays Jackson 3.1.8. 3.2.x targets Boot 4.2 |
| PostgreSQL JDBC | 42.7.14 | BOM |
| PostgreSQL server image | `postgres:18.7-alpine3.25`, digest-pinned | Current stable major; 19.0 is too new. Flyway 12.4 reported no compatibility warning against 18.7 |
| Testcontainers | 2.0.5 | BOM (module and package names changed in 2.x) |
| JUnit | 6.0.3 | BOM |
| Jackson | 3.1.8 | BOM (Boot 4 uses `tools.jackson`) |
| Spotless / ktlint | 8.12.0 / 1.8.0 | Latest stable releases |
| Build/runtime images | `eclipse-temurin:25.0.5.1_2-{jdk,jre}-noble`, digest-pinned | Match the local JDK build |

Official sources: [Spring Boot system requirements](https://docs.spring.io/spring-boot/4.1/system-requirements.html), [Spring Boot support generations (API)](https://api.spring.io/projects/spring-boot/generations), [Kotlin Gradle plugin compatibility](https://kotlinlang.org/docs/gradle-configure-project.html), [Gradle compatibility](https://docs.gradle.org/9.3.0/userguide/compatibility.html), [Adoptium Temurin 25](https://adoptium.net/temurin/releases/?version=25), and the `spring-boot-dependencies`, `spring-modulith-core` and Testcontainers BOM POMs on Maven Central. Dates for Boot generations were cross-checked between the spring.io API and a third-party tracker.

Deferred or excluded: detekt (no stable release supports Kotlin 2.3), MockK, JPA, springdoc/OpenAPI and WireMock (added with the first task that needs them).

## Version selection procedure

Read current official compatibility docs for Spring Boot, Kotlin, Gradle, Spring Modulith, springdoc/OpenAPI, Testcontainers and the AWS SDK/Spring Cloud AWS if used. Select supported versions, verify the dependency graph and wrapper build, and record exact versions in the repository. Prefer framework BOMs over independently pinning managed transitive versions. Pin image versions or digests and record toolchain. Check actual availability of `docker compose`, JDK and Git on the owner's OS. Do not install global tooling or change OS settings without approval.

## References (official starting points, checked 2026-12-09)

- Spring Modulith: https://docs.spring.io/spring-modulith/reference/index.html
- Spring Boot: https://docs.spring.io/spring-boot/index.html
- Kotlin: https://kotlinlang.org/docs/home.html
- Gradle: https://docs.gradle.org/current/userguide/compatibility.html
- GitLab AWS OIDC: https://docs.gitlab.com/ci/cloud_services/aws/
- OpenTofu: https://opentofu.org/docs/
- AWS Free Tier: https://aws.amazon.com/free/

These are reference links, not evidence that any dependency version or account feature is available in the owner's environment.
