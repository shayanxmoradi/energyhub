# Roadmap — deliver a useful slice at every milestone

Time windows are planning targets, not promises. Quality and understanding gates win over dates. Any release may be frozen as a stopping point. Keep `main` green and demoable; tag only a verified release.

| Release | Target window | Complete vertical slice | Gate |
|---|---|---|---|
| v0.0 | Start | Foundation and backlog | Owner accepts scope; tools not yet installed |
| v0.1 | Days 1–2 | Deterministic synthetic meter fixtures, interval readings, history, fixed synthetic tariff estimate; Kotlin/Spring Boot, REST/OpenAPI, PostgreSQL, Docker, tests, GitLab build | Clean clone can run locally; invalid, duplicate, authorization posture and database behavior documented/tested; no external exposure |
| v0.2 | Days 3–4 | Durable outbox, SQS-compatible local queue, independent worker, processing state, retries and DLQ | Duplicate/concurrent delivery, crash/retry, poison-message tests and replay demo |
| v0.3 | Days 5–7 | Authenticated REST and GraphQL, tenant-scoped data, small React dashboard, CI quality gates, first validated OpenTofu plan | Rehearsed demo, test and security evidence; cloud only if separately approved and verified |
| v0.5 | Week 2 | Bounded real AWS demo on ECS Fargate/RDS/SQS/ECR, or documented EC2 fallback; GitLab OIDC, observability, recovery | Verified deploy/smoke/rollback/cleanup, budget and threat checks; distinguish cloud from local |
| v0.8 | Week 3 | Tariff integration, scheduling recommendations, realistic failures, performance experiments, local Kafka comparison | Source terms verified, fallback and time-zone tests, measured results |
| v1.0 | Week 4+ | Portfolio-quality docs, OpenTelemetry, local Kubernetes exercise, reproducible AI engineering experiment | Independent review, recorded demo, evidence-backed limitations and learning checkpoints |

EH-002 delivers metering and reading APIs with opt-in local fixtures; EH-003 delivers tariff modeling and the cost-estimate API. Meter registration/management APIs are outside EH-002.

## Priority when time is short

Freeze feature work and keep the last green release demoable. Prioritize a correct metering path, event reliability, OAuth, real CI and the cloud/IaC story ahead of a polished dashboard or extra infrastructure. Never present planned features as implemented.

## Expansion rules

Add a capability as a new domain module or a new use case in the owning module. Extract a service only if independent scaling, ownership, isolation or release cadence justifies the cost. Add a new datastore, broker, cache, framework or cloud service only after an ADR states the problem and measured or expected trade-off. Prefer additive contracts and migrations. An optional lab may teach a technology without making it part of the production-like runtime.
