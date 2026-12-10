# Project status

Last foundation update: 2026-12-10

- Current milestone: `v0.1` in progress; the repository starts from a single root commit that includes the EH-001 foundation.
- Last completed task: [EH-001](docs/tasks/EH-001.md) — **DONE** (acceptance criteria met; first green remote pipeline recorded). Next task: [EH-002](docs/tasks/EH-002.md) — READY, scope accepted; not started.
- Application code: skeleton only (Spring Boot app, health endpoint, Flyway baseline, module verification). No product feature.
- Git: GitLab (`origin`) is the primary repository and GitHub (`github`) is the public portfolio. Native push mirror ID 4183367 is configured but DISABLED; GitHub main remains behind GitLab main after GitHub rejected a normal push under email-privacy protection. Protected tag wildcard `*` permits no one to create tags; native mirroring includes tags. Unpublished commit metadata still requires a privacy-safe resolution before publication. History starts from one root commit.
- GitLab merge gate: successful pipelines were not required by the project setting when inspected on 2026-12-10; branch protection and review do not by themselves establish that gate.
- CI: Docker-free `.gitlab-ci.yml` (`spotlessCheck` + `:backend:test`). PASS on GitLab: pipeline #3177551968 on `7196371` (1 job, 2 min 23 s; runner log shows Gradle 9.3.0 on Temurin 25.0.5.1). The two earlier pipelines (#3177530542, #3177531595) had errored before running any job because the account lacked identity verification, which has since been completed. Integration tests (Docker) are not run in CI.
- Remediation local checks: `./gradlew clean check` PASS (4 architecture and 6 PostgreSQL integration tests, none skipped); `./gradlew spotlessCheck :backend:test` PASS using up-to-date results. Review of remediation was AI-assisted; no independent human review claimed.
- Local runtime and tests: `./gradlew clean check` PASS (4 unit/architecture + 6 Docker integration tests), `bootRun` and container health UP — details in [EH-001](docs/tasks/EH-001.md).
- Toolchain: JDK Temurin 25.0.5.1, Gradle 9.3.0 wrapper, Kotlin 2.3.21, Spring Boot 4.1.3 ([versions](docs/architecture/TECH_STACK.md), [ADR-005](docs/adr/0005-java-25-baseline.md)).
- AWS account, eligibility, resources and deployment: NOT VERIFIED / NOT CREATED.

## Next action

Resolve private metadata in unpublished history and GitHub email-privacy rejection; review eligible refs and obtain owner authorization before enabling or triggering the mirror. EH-002 is ready but must not be started without a separate request. No cloud account access is needed.

## Open decisions

- AWS account eligibility, region access, network topology, budget and endpoint access (EH-008).
- Public repository licensing and publication (owner decision; keep private until reviewed).
- External electricity price provider and data terms (later milestone).

## Evidence conventions

Use `PASS`, `FAIL`, `NOT RUN`, or `BLOCKED` with actual commands and references. Use `PLANNED`, `READY`, `IN PROGRESS`, `REVIEW`, `DONE`, or `BLOCKED` for tasks. Update this file at task boundaries; it is a summary, not a second issue tracker.
