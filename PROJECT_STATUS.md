# Project status

Last foundation update: 2026-12-10

- Current milestone: `v0.1` in progress; the repository starts from a single root commit that includes the EH-001 foundation.
- Last completed task: [EH-001](docs/tasks/EH-001.md) — **DONE** (acceptance criteria met; first green remote pipeline recorded). [EH-002](docs/tasks/EH-002.md) — **REVIEW** on branch `feat/EH-002-metering` (not merged; awaiting owner review).
- Application code: foundation plus the `metering` module (EH-002, in review): meter and reading schema (Flyway V2), idempotent reading submission, history API, RFC 9457 errors, OpenAPI at `/v3/api-docs` and opt-in synthetic meter fixtures. No meter management, tariffs or cost estimation.
- Git: GitLab (`origin`) is the primary repository and GitHub (`github`) is the public portfolio. Native push mirror ID 4183367 is enabled and its initial update succeeded on 2026-12-10; GitLab and GitHub main matched at `f83251f` after the owner approved publication of the merge commit metadata. Only protected branches are mirrored; keep divergent refs is enabled. Protected tag wildcard `*` permits no one to create tags; native mirroring includes tags. Verify actual remote refs after approved merges. History starts from one root commit.
- GitLab merge gate: successful pipelines were not required by the project setting when inspected on 2026-12-10; branch protection and review do not by themselves establish that gate.
- CI: Docker-free `.gitlab-ci.yml` (`spotlessCheck` + `:backend:test`). PASS on GitLab: pipeline #3177551968 on `7196371` (1 job, 2 min 23 s; runner log shows Gradle 9.3.0 on Temurin 25.0.5.1). The two earlier pipelines (#3177530542, #3177531595) had errored before running any job because the account lacked identity verification, which has since been completed. Integration tests (Docker) are not run in CI.
- Remediation local checks: `./gradlew clean check` PASS (4 architecture and 6 PostgreSQL integration tests, none skipped); `./gradlew spotlessCheck :backend:test` PASS using up-to-date results. Review of remediation was AI-assisted; no independent human review claimed.
- EH-002 local checks: `./gradlew clean check` PASS after the independent-review remediation (28 Docker-free and 65 PostgreSQL tests, none skipped); the review returned CHANGES REQUESTED and the remediation matrix, real-API run and mutation checks are in [EH-002](docs/tasks/EH-002.md). Processing state is deferred to EH-004 (owner-adopted scope clarification of 2026-12-10; the independent re-review must still accept it). Pipeline for the branch: see the merge request; CI runs only the Docker-free tests.
- Local runtime and tests: `./gradlew clean check` PASS (4 unit/architecture + 6 Docker integration tests), `bootRun` and container health UP — details in [EH-001](docs/tasks/EH-001.md).
- Toolchain: JDK Temurin 25.0.5.1, Gradle 9.3.0 wrapper, Kotlin 2.3.21, Spring Boot 4.1.3 ([versions](docs/architecture/TECH_STACK.md), [ADR-005](docs/adr/0005-java-25-baseline.md)).
- AWS account, eligibility, resources and deployment: NOT VERIFIED / NOT CREATED.

## Next action

Verify mirror status and matching main hashes after each approved merge. Independent re-review of the EH-002 remediation, then owner review of the merge request; merge only with owner approval of the final SHA. EH-003 is not started. No cloud account access is needed.

## Open decisions

- AWS account eligibility, region access, network topology, budget and endpoint access (EH-008).
- Public repository licensing and publication (owner decision; keep private until reviewed).
- External electricity price provider and data terms (later milestone).

## Evidence conventions

Use `PASS`, `FAIL`, `NOT RUN`, or `BLOCKED` with actual commands and references. Use `PLANNED`, `READY`, `IN PROGRESS`, `REVIEW`, `DONE`, or `BLOCKED` for tasks. Update this file at task boundaries; it is a summary, not a second issue tracker.
