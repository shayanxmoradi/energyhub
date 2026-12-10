# Engineering standards

These are acceptance standards, not claims about the current code. Prefer the simplest design that meets the current requirements and leaves a clear extension path.

## Kotlin and Spring

- Idiomatic Kotlin: immutable `val` by default, nullability expressed in types, exhaustive handling of state, data classes for value-like DTOs, appropriate value types for units and money. Avoid `!!`, clever chained expressions, generic utility classes and broad exception swallowing.
- Constructor injection, focused use cases, explicit configuration. Separate HTTP DTOs and persistence representations from domain logic where they differ. Do not expose JPA entities or lazy relations directly. Respect Kotlin/JPA proxy and constructor requirements; test actual persistence behavior.
- Name things in domain terms. Comments explain non-obvious intent, invariants or trade-offs; no narration of obvious code, placeholder TODO forests, templated banners or redundant Javadoc. Small coherent changes, no unrelated formatting churn.
- Use ports only for actual boundaries or test seams. No generic base repositories, universal result wrappers, unnecessary factories, or abstraction layers solely to make the project look senior. Avoid mixing blocking JPA with reactive assumptions; use bounded executors and appropriate concurrency primitives.
- Configure a compatible formatter/linter and architecture verification in EH-001. Prefer deterministic automated formatting over subjective styling. Record any static-analysis exclusions narrowly and explain them.

## Architecture and design

- Organize by feature: each module exposes a small public application API in its root package and keeps web, persistence and wiring in `internal` packages. Dependencies point inward (web and persistence depend on the application service and rules, never the reverse) and between modules only through public APIs or documented events. Encode every rule that can be checked mechanically (module boundaries, cycles, forbidden dependencies) in an automated architecture test that fails in CI; a rule with no executable check is a review item.
- Choose patterns for a stated reason. An application service, repository, DTO, injected clock or sealed result type is justified by the boundary or invariant it protects; a new interface, factory, adapter, layer or abstraction needs a recorded reason (current requirement, second implementation or real boundary) in the task file or an ADR. Apply SOLID, KISS, DRY and YAGNI pragmatically: defense in depth such as application rules plus database constraints is intentional duplication, not a DRY violation. No arbitrary size or complexity limits; refactor when a concrete maintainability problem is demonstrable, not to look more sophisticated.
- Keep classes and functions focused on one responsibility, with consistent, business-oriented names and units in names or types. Keep transaction boundaries explicit on the use case and state the isolation level the logic depends on; enforce it rather than inherit it.
- Tracked documents distinguish implemented, planned and deferred capabilities. A scope or contract change is recorded as a clarification in the product spec, task and affected downstream tasks, never only in private notes.

## Contracts, data and reliability

- Validate at the boundary and enforce invariants in domain/data layers. Return documented status codes and problem details. Use stable IDs, bounded pagination, safe sorting allowlists and explicit versioned APIs.
- Write Flyway migrations for schema changes. Test an empty DB and forward migration path. No `ddl-auto=update` for release environments; use validation. Unique constraints and atomic transactions are the final defense against duplicate writes. Test concurrency and rollback, not only happy paths.
- Use UTC instants and explicit domain units; money uses exact decimal arithmetic. Pass a clock where time matters to make tests deterministic. Avoid using `Thread.sleep` as a synchronization strategy in tests.
- Every wait is bounded and every bound is documented with unit and scope: pool acquisition, database lock wait, statement duration, outbound calls and client deadlines. Database lock and statement limits are enforced by the database (a client-side timeout does not cancel server work). Temporary infrastructure failures are never reported as business conflicts: return a retryable status (for example `503` with `Retry-After`) without internals, roll the transaction back and never reuse an aborted transaction.
- For every public API verify, against real persistence, the documented boundary precision (inclusive/exclusive bounds, sub-unit timestamps, supported limits) and pagination consistency, and state the weak or strong consistency contract. Describe isolation and timeout assumptions and test one controlled contention or failure case where they matter. When OpenAPI is published, assert response headers and extension fields in the generated document, not only the runtime behaviour.
- Use explicit timeouts and bounded retries only on retry-safe actions. Document retry and idempotency semantics; use backpressure/bounded batch sizes. Do not swallow failures, report success before persistence, or promise exactly-once distributed delivery.

## Tests and verification

- Unit tests for domain rules, edge cases and invariant violations; integration tests against real PostgreSQL in Testcontainers; HTTP contract/security tests; worker tests for duplicates and crash windows. Prefer a few meaningful assertions to shallow mock interaction tests.
- Check architecture boundaries automatically. Validate migrations, build images and smoke-test the real artifact. Use deterministic fixtures. Do not hard-code machine-specific paths, ports or timing assumptions.
- Add regression tests for bugs. A red test should demonstrate the bug before a repair when practical. Keep test names behavior-oriented. No arbitrary coverage percentage until baseline exists; coverage is diagnostic, not proof of quality.
- Record command, exit result, scope and environment. If Docker, network or credentials block a check, report BLOCKED. Do not substitute mocks and call that integration or cloud verification.

## Security, dependencies and operations

- Deny by default, verify JWT issuer/audience/signature/scopes, enforce resource ownership. No plaintext secrets or real customer data. Prevent injection through parameterized access and validate untrusted inputs. Restrict GraphQL query depth/complexity and avoid N+1 reads where applicable.
- Use supported, compatible versions and lockfiles; review dependency changes and supply-chain risks. Build non-root runtime containers with minimal required permissions and health/readiness. Use least privilege for cloud and GitLab roles.
- Use structured logs with correlation/event IDs, safe error messages, request latency/error metrics and low-cardinality labels. No token, secret or private payload logging. Do not advertise a health endpoint as full availability proof. Track queue lag and DLQ count later.
- Deployment and rollback instructions must be tested. Roll back immutable application images; migrations must be forward-compatible or have a separately approved recovery plan. Do not assume database downgrade is safe.

## Review rubric

Review correctness first, then architecture (cohesion, boundaries, dependency direction, justified abstractions, maintainability) and contract stability, security/cost, operational behavior, and readability. A review that only checks formatting and green tests is incomplete. Reviews are evidence-based: reproduce a finding before asserting it and report what was and was not run. Report concrete findings with file/line, impact, severity, reproduction and smallest fix. A second AI review is useful but not equivalent to independent human review. Human approval and executable evidence are required before presenting a release.

## AI disclosure

No need to imitate human typing or hide provenance. The code should be maintainable regardless of who wrote it. Document actual agent roles, evidence, human decisions and limitations. Do not invent time savings or present a personal project as commercial production experience. Personal learning notes are private (`.local/learning/`) and not part of the repository.
