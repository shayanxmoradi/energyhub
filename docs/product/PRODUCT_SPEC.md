# EnergyHub product specification

## Problem and audience

A fictional energy provider needs a reliable way to ingest smart-meter readings, show customers consumption and estimated cost, integrate tariff data, and recover from failed events. This is a personal reference system inspired by public energy-product workflows; it is not a replica of any commercial product or a regulatory-grade billing platform.

Personas: a customer viewing their own meters and estimates; a simulator submitting meter readings under service credentials; an operator inspecting failed processing and replaying permitted events. Use synthetic identities only.

## First vertical slice (v0.1)

- Create a synthetic meter associated with a synthetic customer reference. Use deterministic local-demo fixtures with stable identifiers, explicitly enabled and excluded from production by default. Meter registration and management APIs are out of scope for EH-002.
- Accept interval readings through REST. Query a meter's submitted reading history with stable ordering and bounded pagination.
- Estimate cost with a versioned fixed synthetic tariff. Return a labelled estimate, currency, tariff reference and calculation period. No invoices or money movement.
- Provide an OpenAPI contract, error responses, health checks and a local reproducible startup.

## Evolution

v0.2: asynchronous processing with durable outbox, worker, state, retries and DLQ. v0.3: OAuth/OIDC, ownership checks, GraphQL read queries and simple dashboard. v0.5: real AWS deployment if account and cost gates pass, monitoring and recovery. Later: dynamic tariff integration, scheduling recommendations, optional notifications and local comparison labs.

## Domain rules

- Readings are **interval consumption**, not cumulative register values. A reading has a stable client-generated ID, meter ID, UTC interval start/end and integer watt-hours (`energyWh`). v0.1 supports exactly 15-minute intervals aligned to UTC quarter-hours, nonnegative energy, and no overlapping intervals for a meter. Use a unique `(meter_id, interval_start)` constraint for the fixed-granularity model; longer or variable intervals require an explicit design change. Bound numeric values and range queries. A future cumulative-reading adapter is a separate feature.
- Persist UTC instants; expose explicit ISO-8601 offsets. Display in `Europe/Berlin` only as a presentation/business-zone choice. Test spring-forward and fall-back when applying local tariff schedules; no assumption of 24 local hours every day.
- Use exact decimal arithmetic (`BigDecimal`) for EUR tariff amounts and cost. Convert Wh to kWh explicitly; define scale, rounding and aggregation policy in tests. Round displayed totals to cents at the agreed boundary, not every intermediate multiplication. No binary floats for money. Estimates exclude taxes and fixed charges unless explicitly modelled.
- A replay of the same reading ID for the same meter and identical canonical payload is safe and returns the existing resource. A reused ID with different data is a conflict, as is a different ID for the same meter and interval. Enforce unique `(meter_id, reading_id)` and `(meter_id, interval_start)`. Enforce database uniqueness and concurrency behavior; do not rely only on a pre-insert lookup. Decide how late/out-of-order and overlapping data are treated, with tests.
- Tariff versions have effective UTC intervals. In the first slice, tariff versions are immutable and non-overlapping, with changes applied prospectively; historical estimates must not silently change when a new tariff arrives. Retroactive corrections and recalculation are later, explicit, auditable features.
- Asynchronous ingestion is eventually consistent; surface `PENDING`, `PROCESSED`, and `FAILED` states as appropriate. Never promise that a successful submission means downstream processing completed. **Scope clarification (owner-adopted 2026-12-10 after the EH-002 independent review, conditional on no earlier consumer needing the state; none does):** processing state is introduced by EH-004, when asynchronous processing exists. Before that (v0.1, EH-002/EH-003) ingestion is synchronous and a stored reading carries no state field: a `201`/`200` means only that the reading is durably persisted and implies no downstream processing. EH-004 adds the state additively; EH-005 extends it with failure and retry semantics. This is a scope clarification, not an implemented capability.

## REST contract baseline

Proposed reading paths to be formalized in EH-002:
- `POST /api/v1/meters/{meterId}/readings`: create a durable reading submission. `201 Created` with Location for new submissions, `200 OK` with current resource for identical replay, `409 Conflict` for incompatible reuse or overlap, validation error for malformed/invalid payload. Creation means the submission exists, not that processing finished. v0.1 may process inline; v0.2 preserves this contract while moving processing to the worker.
- `GET /api/v1/meters/{meterId}/readings/{readingId}`: read the submission. Processing state is added by EH-004 (not part of EH-002; see the scope clarification above).
- `GET /api/v1/meters/{meterId}/readings`: paginated history, bounded filters. `from` is inclusive and `to` exclusive on `intervalStart` and are compared exactly, whatever sub-microsecond precision is supplied. Offset pagination has no snapshot: readings arriving between page requests can shift pages (documented weak consistency).
- Temporary database conditions (lock wait, pool exhaustion) return `503` with `Retry-After`; identical retries are safe because ingestion is idempotent.
Unknown meter identifiers return `404 Not Found`; reading submissions never create meters implicitly.

EH-003 owns the tariff model and `GET /api/v1/meters/{meterId}/cost-estimate`: estimated energy cost for a bounded time range. Document whether pending records are excluded; default to processed readings only.

Use consistent RFC 9457-style problem details without internals. Exact DTO and schema definitions live in versioned contracts/code; review changes before breaking consumers. GraphQL later serves read aggregates, not duplicate mutation paths.

## Explicit non-goals

No real customer records, utility market communication protocols, legal invoices, payments, smart-grid device control, live trading, or claims of regulated compliance. No LLM feature in the application merely to demonstrate AI. The AI component is the development process itself.

## Quality objectives

Early acceptance is correctness and reproducibility on a developer machine, not a fictional availability or throughput SLA. Establish a modest load-test scenario later, record hardware, dataset, duration, request mix and results, and set measurable targets from evidence. A public deployment must have authentication, TLS, ownership checks and cost approval first.
