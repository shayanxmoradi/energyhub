# Multi-agent workflow

## Single source of truth

Codex and Antigravity discover root `AGENTS.md`; Claude Code can use AGENTS.md or the included `CLAUDE.md` import depending on version/configuration. Always explicitly direct a new session to read AGENTS.md. Do not assume automatic discovery is enforcement. Verify installed tool behavior and keep only one authoritative rules file.

Official references (checked 2026-12-09):
- Codex: https://developers.openai.com/cookbook/examples/codex/iterating-development-workflows-with-codex
- Claude Code: https://code.claude.com/docs/en/memory
- Antigravity: https://antigravity.google/docs/learn/prompting/

## Sequential mode (default)

Use one local checkout. Start with the active task and current diff. The agent plans briefly, implements a bounded change, runs checks and records evidence. Review the diff before approving a commit. Use feature branches `feat/EH-002-metering` etc.; create small, atomic, meaningful commits throughout the task when authorized, separating domain logic, persistence, API, tests, infrastructure and documentation where appropriate. Use the owner’s verified GitHub-associated commit email approved for public commit metadata for local commits. Preserve individual commits with regular non-squash merge commits by default. Do not fabricate activity, backdate or create empty commits, or split changes artificially to inflate contribution counts. Agent attribution can remain.

Switch agents before quota exhaustion when possible: stop starting new changes, write a handoff in `.local/handoffs/`, record verified checks in the tracked task file and `PROJECT_STATUS.md`, and commit a reviewed checkpoint if approved. If unfinished, keep it on the feature branch with an honest WIP checkpoint or uncommitted changes. Do not merge to main solely to switch tools. The next agent reads the diff, the tracked task and status, and the private handoff if present, verifies key state, and continues. If quota ended suddenly, the next agent reconstructs state from Git and actual files; no destructive reset.

## Parallel mode (later)

Use distinct Git worktrees and branches for non-overlapping tasks; assign explicit file ownership. Do not run two agents in the same working tree. Stabilize contracts before parallel implementation; sequence database migrations and shared build changes. Review and merge one branch at a time, rerunning checks after integration. Do not reuse the same local database between concurrent destructive tests; use unique Compose project names/ports or isolated Testcontainers. Shared status updates are coordinated by the owner, not independently overwritten.

## Public portfolio synchronization

GitLab is the primary development repository. Push feature branches there and manage merge requests and CI with the authenticated GitLab API or CLI. GitHub is the public portfolio, not an independent development source; do not routinely push there directly. Native GitLab push mirroring maintains GitHub automatically using a dedicated repository-scoped SSH deploy key; verify GitLab and GitHub main hashes and the complete reviewed commit history after approved merges; never publish unreviewed feature branches. Only protected branches are eligible, but native mirroring includes every source tag. The `*` protected-tag rule currently permits no one to create tags. Do not create a tag without explicit owner approval or add a protected branch without a public-exposure review. Before changes to mirror scope or manually triggering publication, verify effective rules, audit every eligible branch and tag and their reachable history, and obtain owner authorization for the reviewed publication. Inspect commit author, committer and tagger metadata as well as file contents; also inspect the identity metadata and message trailers GitLab will generate for merge or squash commits. Prior consent to publish a specific commit does not authorize future personal metadata. Different mirror credentials or a successful push do not establish that private metadata is safe to publish. Preserve divergent refs and existing protections, and verify remote refs after approved merges. Investigate failures rather than bypassing protections. Private learning material remains under `.local/`.

GitLab mirroring does not wait for CI: complete review, privacy checks and applicable CI checks before an authorized merge. Verify the current merge gate rather than assuming successful pipelines are enforced; see PROJECT_STATUS.md for the latest observation.

## Review mode

A reviewing agent first reads task acceptance, diff and relevant ADRs; it should not rewrite code before reporting concrete findings. Ask it to look for real bugs, architectural leaks, security, cost, failure recovery and inadequate tests, not style-only churn. Implement fixes as a bounded follow-up. For high-risk changes, require explicit owner review even if two agents agree.

## Context and quota efficiency

Read only the active task, relevant sections and touched code. Use concise plans, short handoffs and summaries rather than repeated full-repo scans or enormous prompts. Keep tool transcripts private unless reviewed; log only useful observations without secrets. Do not use multiple accounts or other techniques to bypass provider limits. Provider-specific usage limits still apply.

## Private local workspace

Personal and temporary material lives in the git-ignored root directory `.local/`. It is optional: the repository must build, test, run and be resumable without it, so everything another engineer needs (decisions, status, verification evidence, blockers, next action) is recorded in tracked files.

| Path | Content |
|---|---|
| `.local/learning/` | Personal learning notes and planned checkpoints |
| `.local/interview/` | Interview preparation, application and recruitment context |
| `.local/handoffs/` | Temporary agent handoffs for switching agents |
| `.local/agent-memory/` | Personal agent context and working memory |
| `.local/prompts/` | Private prompts |
| `.local/progress/` | Personal learning progress and open personal items |
| `.local/scratch/` | Temporary experiments |

Agents read `.local/` when it exists and is relevant, never require it, and never stage, commit or push it. Stage explicit paths only (no `git add .` or `git add -A`) and review `git diff --cached` before every commit. Report any accidentally tracked private file (`git ls-files .local` must print nothing). See [ADR-006](../adr/0006-private-workspace.md).

## Evidence and experiments

Record verification as command, result and scope in the task file. For an AI repair experiment, use a small controlled defect, fixed tests, comparable inputs and recorded attempts/time; do not generalize from one run. Optional MCP only after the owner approves the server, data access and permissions. Never connect employer systems to this repository.
