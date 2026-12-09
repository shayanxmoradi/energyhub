# ADR-006: Private local workspace and public repository hygiene

Status: Accepted (owner-directed on 2026-12-09) | Date: 2026-12-09 | Related: ADR-004

## Context and actual problem

ADR-004 made the repository the shared memory between coding agents and mentioned handoffs. In practice that put personal learning notes, interview preparation, agent handoffs and private prompts next to engineering artifacts. The repository is intended to be presentable as an independent, AI-assisted engineering project, and it already exists on two remotes.

## Decision and scope

- A git-ignored root directory `.local/` holds personal and temporary material: `learning/`, `interview/`, `handoffs/`, `agent-memory/`, `prompts/`, `progress/`, `scratch/`.
- Tracked files contain only engineering artifacts: code, tests, build and deployment configuration, ADRs, architecture, product and engineering documents, task evidence and objective status.
- Verification evidence, decisions, blockers and the next action are recorded in tracked files (task file, `PROJECT_STATUS.md`, ADRs), so the project is resumable when `.local/` is absent. `.local/` is never required to build, test or run.
- Agents stage explicit paths only, review the staged diff before every commit, and report any accidentally tracked private file.
- AI involvement stays disclosed (README and engineering standards).

This clarifies where ADR-004's "handoffs" live: temporary agent handoffs are private (`.local/handoffs/`); what another engineer needs is in tracked task and status files. ADR-004's other decisions are unchanged.

## Alternatives considered

- Keep everything tracked: simplest, but publishes personal material.
- A separate private repository for notes: extra moving parts for a single-owner project; `.local/` is simpler and equally ignorable.
- Rewrite Git history to remove earlier private files: not done; see the publication risks in the task report.

## Consequences, failure modes, cost and trade-offs

- `.gitignore` does not untrack files that were already committed; those were removed from the index explicitly. Earlier commits still contain them.
- Private notes are not backed up by Git. Back them up separately if they matter.
- Agents must read the private workspace opportunistically; instructions must not depend on it.

## Verification and migration / reversal plan

`git ls-files .local` prints nothing; `git check-ignore .local/x` matches; `./gradlew check` passes without `.local/`. To reverse, supersede this ADR and move files back.

## Owner decision and supersedes

Owner requested this structure. Amends ADR-004's handoff location; supersedes nothing else.
