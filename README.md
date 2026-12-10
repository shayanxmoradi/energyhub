# EnergyHub

A personal, AI-assisted engineering project exploring reliable energy metering, tariff estimation and external integrations. Built incrementally as a production-minded reference system, not an actual utility billing system or an implementation of any employer's internal software.

**Status: EH-001 foundation done.** A runnable Kotlin/Spring Boot skeleton with PostgreSQL, Flyway, a health endpoint and enforced module checks exists, with a passing Docker-free GitLab pipeline. There are no product features, deployments or benchmarks yet. See [current status](PROJECT_STATUS.md).

## Start here

1. Read the [product specification](docs/product/PRODUCT_SPEC.md), [architecture](docs/architecture/ARCHITECTURE.md), [roadmap](ROADMAP.md) and [project status](PROJECT_STATUS.md).
2. Build and run with the commands below.
3. Coding agents (Codex, Claude Code, Google Antigravity) start from [AGENTS.md](AGENTS.md); [the resume prompts](docs/engineering/RESUME_AGENT.md) support switching agents. Work happens on feature branches with small, reviewed commits.

## Build, test and run

Prerequisites: JDK 25 (Eclipse Temurin; the Gradle daemon is pinned to 25 and fails if it is missing), Docker with Compose v2, Git. Gradle itself is not needed; use the wrapper.

```sh
./scripts/init-local-env.sh          # once: creates the git-ignored .env with a random DB password
docker compose up -d --wait          # PostgreSQL on 127.0.0.1:55432 (loopback only)
./gradlew :backend:bootRun           # application on http://127.0.0.1:8080
curl -s http://127.0.0.1:8080/actuator/health
```

```sh
./gradlew check                      # format/lint, architecture tests, Docker integration tests
./gradlew :backend:test              # fast tests, no Docker
./gradlew :backend:integrationTest   # PostgreSQL in Testcontainers, needs Docker
./gradlew spotlessApply              # auto-format Kotlin and Gradle scripts
docker compose down                  # stop the database (add -v to also delete its data volume)
```

### Metering API demo (local only)

The API has no authentication and listens on loopback only; it must not be exposed to a network or the cloud. Demo meters are opt-in and never loaded by default. The first run against an existing database applies migration V2 permanently.

```sh
ENERGYHUB_METERING_FIXTURES_ENABLED=true ./gradlew :backend:bootRun
M=00000000-0000-4000-8000-000000000001     # fixture meters: ...0001, ...0002, ...0003
curl -si -X POST http://127.0.0.1:8080/api/v1/meters/$M/readings -H 'Content-Type: application/json' \
  -d '{"readingId":"11111111-1111-4111-8111-111111111111","intervalStart":"2026-12-01T10:00:00Z","intervalEnd":"2026-12-01T10:15:00Z","energyWh":250}'   # 201 + Location; repeat: 200; changed energyWh: 409
curl -s "http://127.0.0.1:8080/api/v1/meters/$M/readings?size=10"                                     # history, oldest first
curl -s http://127.0.0.1:8080/v3/api-docs                                                              # OpenAPI document
```

Unknown meters return 404 and are never created. `from` (inclusive) and `to` (exclusive) are compared exactly with the stored values, whatever sub-microsecond precision is given. A request that waits on a database lock gets `503` with `Retry-After` after `ENERGYHUB_DB_LOCK_TIMEOUT_MS` (default 2000) and may be retried identically; `ENERGYHUB_DB_STATEMENT_TIMEOUT_MS` (default 5000) caps each statement. Errors are `application/problem+json`. Rules and decisions: [EH-002](docs/tasks/EH-002.md).

Container image (optional): `docker build -f backend/Dockerfile -t energyhub-backend .`. Inside a container set `ENERGYHUB_DB_HOST=postgres` and the `ENERGYHUB_DB_*` variables, and publish the port to loopback only (`-p 127.0.0.1:8080:8080`).

Versions are defined in `gradle/libs.versions.toml` and explained in [the technology stack](docs/architecture/TECH_STACK.md). Port 55432 is used because 5432 is commonly taken by another local PostgreSQL; change `ENERGYHUB_DB_PORT` in `.env` if needed.

## Working agreements

- [AGENTS.md](AGENTS.md) is the authoritative short instruction file for coding agents; [CLAUDE.md](CLAUDE.md) imports it for compatibility.
- [Engineering standards](docs/engineering/ENGINEERING_STANDARDS.md), [definition of done](docs/engineering/DEFINITION_OF_DONE.md), and [agent workflow](docs/engineering/AGENT_WORKFLOW.md) explain the details.
- [Technology stack](docs/architecture/TECH_STACK.md) records accepted choices and deferred alternatives. Selected and verified versions are recorded there.
- [Cloud cost policy](docs/operations/CLOUD_COST_POLICY.md) is mandatory before creating any real cloud resources.
- [Task queue](docs/tasks/BACKLOG.md) is the ordered implementation plan; each task records its own verification evidence.
- A git-ignored `.local/` directory holds personal notes and working memory (see [AGENTS.md](AGENTS.md)). Nothing in it is needed to build, test or run the project.

## Planned application shape

One GitLab monorepo. Begin with a Kotlin/Spring Boot application, PostgreSQL and verified module boundaries (done in EH-001). Add a separate event worker when asynchronous processing warrants it. Local development uses Docker Compose; a bounded AWS demo is a separate, optional deployment. No paid services are required to start.

All code, repository documentation and commit messages use English. Only synthetic customer and meter data may be used. No former or current employer source code, credentials, or confidential artifacts may enter this project.

## AI-assisted development disclosure

The project intentionally uses coding agents for implementation, testing and review under human direction. The owner is responsible for scope, acceptance and explaining design choices. Record actual verification and distinguish agent-generated suggestions from demonstrated facts. Do not claim human-only authorship or production experience from a personal demo.
