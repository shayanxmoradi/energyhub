# ADR-002: PostgreSQL and reliable asynchronous processing

Status: Accepted design direction | Date: 2026-12-09

Context: Meter readings and cost estimates require integrity; external processing may retry or fail.

Decision: PostgreSQL with explicit schema/table ownership, Flyway and transaction constraints. v0.1 inline processing; v0.2 transactional outbox + SQS Standard + DLQ + idempotent worker. One physical database initially, with ownership split and read-only projections documented in the architecture.

Alternatives: direct database/queue dual write (lost events or inconsistencies); Kafka as primary (higher operational burden); database-per-service immediately (too costly for learning scope).

Consequences: At-least-once delivery and eventual consistency are explicit. Relay and worker need crash recovery and duplicate tests. The local queue emulator is not proof of AWS behavior. Reassess storage and ordering only when requirements justify them.
