# Project status

Last foundation update: 2026-12-09

- Current milestone: `v0.1` in progress; the repository starts from a single root commit that includes the EH-001 foundation.
- Active task: [EH-001](docs/tasks/EH-001.md) — **REVIEW** (implemented and verified locally; first remote CI result pending).
- Application code: skeleton only (Spring Boot app, health endpoint, Flyway baseline, module verification). No product feature.
- Git: GitLab (`origin`) is the primary repository; GitHub (`github`) is the public portfolio mirror and carries the identical `main` (verified by `git ls-remote`, 2026-12-09). History starts from one root commit.
- CI: Docker-free `.gitlab-ci.yml` (`spotlessCheck` + `:backend:test`, owner decision 2026-12-09). BLOCKED: both pipelines created by the first pushes (#3177530542 on `2ede5b1`, #3177531595 on `399e472`) ended in `error` without running any job, because GitLab requires account identity verification to run CI jobs. This is an account precondition, not a code failure; the CI configuration is therefore still unexecuted remotely. EH-001 stays in REVIEW.
- Local runtime and tests: `./gradlew clean check` PASS (4 unit/architecture + 6 Docker integration tests), `bootRun` and container health UP — details in [EH-001](docs/tasks/EH-001.md).
- Toolchain: JDK Temurin 25.0.5.1, Gradle 9.3.0 wrapper, Kotlin 2.3.21, Spring Boot 4.1.3 ([versions](docs/architecture/TECH_STACK.md), [ADR-005](docs/adr/0005-java-25-baseline.md)).
- AWS account, eligibility, resources and deployment: NOT VERIFIED / NOT CREATED.

## Next action

Complete GitLab identity verification (account owner; no payment is required to be added by an agent), rerun the pipeline and record its result; then accept EH-001 and decide whether EH-002 becomes READY. No cloud account access is needed.

## Open decisions

- AWS account eligibility, region access, network topology, budget and endpoint access (EH-008).
- Public repository licensing and publication (owner decision; keep private until reviewed).
- External electricity price provider and data terms (later milestone).

## Evidence conventions

Use `PASS`, `FAIL`, `NOT RUN`, or `BLOCKED` with actual commands and references. Use `PLANNED`, `READY`, `IN PROGRESS`, `REVIEW`, `DONE`, or `BLOCKED` for tasks. Update this file at task boundaries; it is a summary, not a second issue tracker.
