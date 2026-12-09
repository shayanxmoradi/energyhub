# Implementation backlog

EH-001 is DONE; the owner accepted EH-002 scope during remediation, so EH-002 is READY but not started. A task becomes READY when its prerequisites are done and the owner accepts scope. The roadmap is not proof of completion. Materially revise task estimates/criteria before execution, not after declaring done.

| ID | Milestone | Outcome | Prerequisite | State |
|---|---|---|---|---|
| [EH-001](EH-001.md) | v0.1 | Build, module verification, local runtime skeleton | Foundation | DONE |
| [EH-002](EH-002.md) | v0.1 | Metering with opt-in synthetic fixtures, reading submission and REST contract | 001 | READY |
| [EH-003](EH-003.md) | v0.1 | Fixed tariff estimate, CI, first demo | 002 | PLANNED |
| [EH-004](EH-004.md) | v0.2 | Outbox, queue and independent worker | 003 | PLANNED |
| [EH-005](EH-005.md) | v0.2 | Retries, DLQ, recovery and replay | 004 | PLANNED |
| [EH-006](EH-006.md) | v0.3 | OAuth/OIDC and ownership enforcement | 005 | PLANNED |
| [EH-007](EH-007.md) | v0.3 | GraphQL, dashboard and local demo | 006 | PLANNED |
| [EH-008](EH-008.md) | v0.3–0.5 | AWS costed plan and approved IaC deployment | 006, CI | PLANNED |
| EH-009 | v0.5 | GitLab OIDC deployment, rollback, teardown and smoke evidence | 008 | PLANNED |
| EH-010 | v0.5 | Actuator/Micrometer, Grafana/Prometheus and cloud log/metric checks | 005, 008 for cloud | PLANNED |
| EH-011 | v0.8 | External tariff adapter, source licensing, DST and fallback | 007 | PLANNED |
| EH-012 | v0.8 | Cost-aware scheduling, resilience and load-test evidence | 011 | PLANNED |
| EH-013 | v0.8 | Kafka local comparison lab; cache only if measured need | 005 | PLANNED |
| EH-014 | v1.0 | OpenTelemetry tracing, local Kubernetes deployment lab | 010 | PLANNED |
| EH-015 | v1.0 | Controlled agentic repair experiment and portfolio release | applicable gates | PLANNED |

Dependency supply-chain follow-up: [artifact verification](DEPENDENCY-VERIFICATION.md) is deferred and does not block EH-002.

Expand later items into task files using the [template](TASK_TEMPLATE.md) before starting them. Prefer smaller tasks if a coding session or quota cannot safely complete the work. If time is short, prioritize the latest green demo over new feature count.
