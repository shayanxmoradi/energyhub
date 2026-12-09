# Cloud cost and access policy

**Default: local only, zero out-of-pocket cloud spending.** No AWS account or credit balance has been verified. This is a policy, not a budget configuration or deployed guardrail.

## Cloud preflight (owner must approve)

1. Confirm account type, previous eligibility, remaining eligible credit, expiry, regional access, permitted services and any automatic upgrade conditions. New eligible Free Plan accounts currently receive USD 100 in initial credits and can earn up to USD 100 more; access is restricted and the account ends at credit exhaustion or six months. Paid accounts may charge for ineligible or excess usage. Do not create another account to circumvent eligibility.
2. Confirm target region (prefer Frankfurt if available), quotas and actual service availability. Estimate gross charges and credit coverage for the exact topology and runtime, including public IPv4, storage, snapshots, network egress, image storage, logs and DNS/TLS if needed. Use AWS Pricing Calculator; record inputs/date/assumptions. Owner approves the concrete estimate and duration before provisioning.
3. Configure and verify billing alerts/credit notifications where available. Suggested first test ceiling: USD 5 of eligible credits for one short demo session, subject to owner approval; zero out-of-pocket target. Alerts can lag and are not a hard spend cap. If cost cannot be bounded with confidence, stay local. Do not upgrade or activate paid-only features without explicit separate approval.
4. Use least-privilege temporary credentials and a dedicated deployment role. No root access, no permanent keys in GitLab. Bootstrap IAM/OIDC under owner approval; later GitLab jobs use ID tokens and STS with trust constrained to the intended project/ref/environment and appropriate audience. Cloud plan/apply and teardown require manual gates; never `-auto-approve`.
5. Protect OpenTofu state and plans as sensitive even if variables are marked sensitive. Start local state only for single-owner experiments and secure its storage/backup; consider encrypted remote state with locking and restricted IAM after approving its cost. Never commit state, plans or real tfvars. Commit provider lockfiles. Do not output secrets in CI artifacts.

## Preferred and fallback topology

Preferred: two small, right-sized ECS Fargate services (API and worker), private RDS PostgreSQL, SQS/DLQ, ECR, CloudWatch with bounded retention. Determine VPC routes and egress for ECR, logs and SQS; compare NAT, VPC endpoints and other safe options rather than blindly adding expensive resources. Choose a secure reachable demo path before deploy: private access/tunnel or verified TLS endpoint, with authentication and restricted ingress. No public plaintext API, public database, unrestricted management ports or public Grafana. A public load balancer/TLS certificate/domain may cost money or require prerequisites; defer if not approved.

Fallback: one small EC2 instance running Docker Compose with private database access, bounded security groups and controlled access (e.g. verified session/tunnel). Still use real SQS and OpenTofu where supported. This demonstrates EC2, not ECS/RDS. If neither is feasible on the account, use local Compose and a validated/sandboxed IaC plan; describe it as NOT DEPLOYED.

Never add EKS, MSK, NAT Gateway, multi-AZ database, always-on load balancer, paid observability or managed cache by default. Tag resources with project, environment and expiry. Set retention and lifecycle policies. Only use synthetic data.

## Before and after every real demo

Before: inspect plan resource list and costs; confirm account/region, security, permissions, runtime limit, expected credits and approval. Apply only the reviewed saved plan with matching inputs and authorized identity; protect it as sensitive. Validate endpoint, auth, smoke test, logs and rollback. Record actual resources and observed behavior, not credentials.

After: request owner approval to destroy the demo environment. Review destroy plan, preserve needed synthetic demo evidence, then remove resources. Check all relevant regions and resource types, including EBS, RDS snapshots, ECR images, Elastic IP/public IP allocations, load balancers, NAT/endpoints, CloudWatch logs, S3 state and buckets, queues, DNS and secrets. Keep only explicitly approved persistent items and their cost. Confirm billing/credit changes after the normal reporting delay. Do not describe a stopped instance as full cleanup. Do not destroy shared/bootstrap resources by accident.

## Official sources (checked 2026-12-09)
- AWS plan eligibility and expiry: https://docs.aws.amazon.com/us_en/awsaccountbilling/latest/aboutv2/free-tier-plans.html
- AWS Free Tier FAQs: https://aws.amazon.com/free/free-tier-faqs/
- AWS Budgets notification delay: https://docs.aws.amazon.com/cost-management/latest/userguide/bcm-lite-use-budget.html
- AWS Pricing Calculator: https://calculator.aws/
- GitLab AWS OIDC: https://docs.gitlab.com/ci/cloud_services/aws/
- OpenTofu: https://opentofu.org/docs/
