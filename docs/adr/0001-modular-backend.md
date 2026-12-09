# ADR-001: Modular backend first

Status: Accepted design direction | Date: 2026-12-09

Context: The project must deliver an early demo and support later features while demonstrating backend and platform skills.

Decision: Kotlin/Spring Boot modular monolith, capability packages and executable architecture checks. Start with one deployable. Add a separately runnable event worker in v0.2 when queue processing is introduced. Use ports/adapters where integration or isolation requires them, not by rote.

Alternatives: full microservices (too many failure modes and deployment costs for this scope); one unstructured application (weak boundaries); serverless-first (less direct Spring Boot practice).

Consequences: Simple initial operations and testability. Independent scaling is limited until extraction. Keep module contracts explicit; extract only with evidence. Version selection and module verification remain implementation tasks.
