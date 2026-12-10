# Architecture

Status: accepted design direction. The foundation (EH-001, done) and the `metering` module (EH-002, in review: meters, idempotent interval readings, REST API) exist; all other modules are design only. See [ADRs](../adr/README.md).

## Context and deployment evolution

```mermaid
flowchart LR
  Sim[Meter simulator] -->|REST| API[Modular Spring Boot API]
  UI[Demo dashboard] -->|REST / GraphQL| API
  IdP[OIDC provider] -.-> API
  API -->|Submission + outbox transaction| DB[(PostgreSQL)]
  API --> Relay[Outbox relay]
  Relay --> Q[SQS-compatible queue]
  Q --> Worker[Spring Boot event worker]
  Q --> DLQ[Dead-letter queue]
  Worker -->|Atomic processing + dedupe| DB
  API -->|Processed data queries| DB
  API -.-> Obs[Metrics / logs / traces]
  Worker -.-> Obs
```

This is the v0.2+ target, not a description of a running system. EH-002 uses explicitly enabled deterministic synthetic meter fixtures for local demonstrations; unknown meters return 404 and submissions never create meters. Fixture loading is disabled by default for future production environments. Meter management APIs are out of scope. EH-003 owns tariffs and the cost-estimate API. In v0.1 (EH-002) the API owns a synchronous local use case that validates and durably persists a reading in one transaction; there is no downstream processing and no processing state, so a stored reading is final for EH-003. v0.2 (EH-004) introduces processing behind the outbox/queue and adds the processing state to the resource additively, keeping the existing contract compatible. The relay can initially run inside the API deployment; split it only if justified. Both deployables are independently runnable, but not a full microservice fleet.

## Repository and modules

One Gradle Kotlin DSL build at the repository root (single wrapper, version catalog, shared formatting) with one subproject, `backend/`, whose capability packages live under `dev.energyhub`. Add `worker/` as a second subproject only when EH-004 requires it; it joins the existing build without duplicating tooling. Avoid creating empty folders or layers before a feature exists.

| Module | Owns | Exposes |
|---|---|---|
| metering | Meter registry, submissions, validation, dedupe and reading processing | Submission and reading use cases; versioned reading event |
| tariffs | Tariff versions, pricing source and effective intervals | Tariff lookup and tariff change event when needed |
| billing | Estimated cost and rounding policy (not invoices) | Estimate query |
| analytics | Consumption projections and aggregates, when justified | Read model queries |
| customers | Customer-to-meter ownership model, when needed | Authorization scope lookup |
| integration | External provider adapters, retries and source provenance | Provider interfaces and mapped domain data |
| flexibility | Suggested cost-aware consumption windows | Recommendation query |
| notifications | Optional notifications, later | Explicit notification use cases |

Security, persistence configuration and observability are infrastructure concerns, not a god-domain module. Keep shared primitives minimal and stable. Organize each capability by domain/application/adapter boundaries only where meaningful; simple features can use fewer files. The Spring Modulith public package or explicit named interfaces expose only intentional contracts. Verify no cycles, no access to internals and allowed dependencies in automated tests. EH-001 implements this as `ModuleBoundariesTest`: it verifies the real application and also proves, against fixtures in a separate source set (`backend/src/architectureFixtures`), that an internal-package access and a cycle are rejected. With no application module yet, the real-code check is trivially satisfied; it starts to bind when EH-002 adds `metering`. Each direct sub-package of `dev.energyhub` is a module; each module owns a database schema (V1 creates `metering`).

## Dependency and data ownership

Initially one PostgreSQL database and one deployable. Metering owns its tables; tariffs owns tariff tables; billing queries explicit metering/tariff APIs. Avoid direct cross-module table access in application code. In v0.2 the API and worker share a physical database deliberately as a cost/complexity trade-off: the API owns submission/outbox tables; the worker owns processed-reading and deduplication tables. API may read a documented processed projection through a read-only query adapter; no cross-process writes to the other's tables. Worker updates its own processing-result record; API derives status from submission plus result. A missing result is pending, not automatically failed. A known terminal failure may be recorded only when it can be safely correlated; an unparseable DLQ message without a valid identity remains an operator incident rather than a fabricated submission status. Separate write privileges where practical; migrations run once through a dedicated release job for cloud. No claim of independent database-per-service. An extraction requires a contract and migration ADR.

## Reliability mechanics (v0.2)

- In one database transaction persist the submission and immutable outbox event. Never dual-write a database and queue as if atomic.
- Relay leases a bounded batch, sends to the broker, and marks publication only after successful send. Recover stale leases. A crash after send but before marking can republish; accept that explicitly.
- Use versioned event envelope with `eventId`, `type`, `schemaVersion`, `occurredAt`, `correlationId`, and minimal data. No secrets or personal data. `MeterReadingSubmitted.v1` identifies the logical event.
- Worker validates version and payload. Commit deduplication record (unique event ID) plus processed result/business effect in a single transaction. Acknowledge only after commit; repeated delivery returns no duplicate effect. Database uniqueness also protects reading identity. No promise of exactly-once message delivery.
- Bound retries, timeout and message visibility; use backoff with jitter where appropriate. Separate transient and permanent failures; poison messages go to DLQ under documented redrive policy. Operator replay requires approval and preserves event identity unless performing a deliberately documented correction.
- Out-of-order readings are handled by identity and time interval, not queue arrival order. If a business requirement later needs strict ordering, evaluate partitioning/FIFO and its trade-offs separately.

## Interfaces and infrastructure

REST handles commands and ordinary reads; GraphQL adds read aggregation; OpenAPI is the REST contract; event schema is versioned independently. Do not expose JPA entities. Explicit validation, bounded pagination and parameterized queries. Use timeouts, narrow retry policies and circuit breakers only where failure modes justify them.

Local: Docker Compose with PostgreSQL; add queue emulator, Keycloak and observability profiles as needed. Local-only unsecured pre-auth slice must bind to loopback, use synthetic data and never be deployed. Cloud: prefer ECS Fargate API and worker, ECR, RDS PostgreSQL, SQS/DLQ, IAM, CloudWatch. EC2 + Compose is a documented fallback; no EKS/MSK/NAT by default. Infrastructure is created by OpenTofu after manual authorization; see cost policy.

## Security and operations

Use OIDC provider-issued access tokens, validate issuer, audience, signature, expiration and scopes. Enforce object-level ownership in application logic on REST and GraphQL. Distinct simulator and operator privileges. TLS for remote access; no public database, queue admin, actuator internals or dashboards. Use non-root containers, secret injection, least-privilege task roles, restricted network paths. Limit log retention, metrics cardinality and request sizes; never expose tokens or private payloads. Provide health/readiness endpoints and a recovery runbook.

## Architecture verification and change policy

Use Spring Modulith structural verification and module integration tests; complement with database integration tests and contract tests. A dependency diagram is evidence only when generated from real code or clearly labelled conceptual. ADRs are short, immutable decisions; supersede rather than silently rewrite accepted decisions. New modules, services or major infrastructure choices require a documented problem, alternatives, cost and migration path.
