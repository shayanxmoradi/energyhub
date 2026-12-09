# ADR-003: Local-first, bounded AWS demo

Status: Accepted direction; exact cloud topology pending account preflight | Date: 2026-12-09

Context: The owner wants hands-on AWS experience with near-zero out-of-pocket cost.

Decision: Docker Compose local, OpenTofu-managed short-lived AWS demo. Prefer ECS Fargate/RDS/SQS/ECR with least-privilege IAM and protected remote access; EC2/Compose as fallback. No EKS, MSK or NAT Gateway by default. No external deployment before OAuth, ownership checks and TLS/access controls. Owner approves a concrete costed plan before any real action.

Alternatives: local only (less AWS evidence); permanent cloud environment (ongoing cost); serverless-first (different backend runtime trade-offs).

Consequences: Demo need not remain online. Free-tier eligibility and credit balance must be verified; zero cost is a goal, not a guarantee. A fallback is not evidence that Fargate or RDS was deployed.
