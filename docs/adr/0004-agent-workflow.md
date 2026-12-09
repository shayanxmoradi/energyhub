# ADR-004: Shared repository for agent continuity

Status: Accepted | Date: 2026-12-09

Context: Coding-agent quotas are limited; work may switch between Codex, Claude Code and Antigravity.

Decision: One short AGENTS.md, task-scoped context, commits, handoffs and observed test results. Sequential work on the same local checkout initially; parallel branches/worktrees only for disjoint tasks after contracts stabilize. Independent review for high-risk changes. Human owner approves meaningful decisions.

Alternatives: separate agent histories (context lost); simultaneous edits in one checkout (conflicts); duplicate long tool-specific instructions (drift and wasted tokens).

Consequences: Handoffs require discipline. Tool instructions are not enforcement; use permissions, branch policies and executable checks. Do not claim human-only authorship or hide agent use.
