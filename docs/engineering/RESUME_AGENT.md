# Agent switching prompts

Private state is optional: use `.local/` when present, but never rely on it. Never stage or commit `.local/`.

## Resume active implementation

```text
Read AGENTS.md and PROJECT_STATUS.md. Read the active task and, if `.local/handoffs/` exists, the latest private handoff for that task (the tracked task file and status must suffice without it). Inspect the current branch, git status, diff, and recent commits. Verify the last reported checks against actual files/output; do not assume success or discard uncommitted work. Continue only the active task within its acceptance criteria. Preserve accepted decisions. Run relevant checks and record exact results in the task file and PROJECT_STATUS.md, write a private handoff to `.local/handoffs/`, and stop for my review. Do not deploy, merge, or push without approval.
```

## Independent review

```text
Review the active task's changes against AGENTS.md, acceptance criteria and relevant ADRs. First report concrete findings (file/line, impact, severity and minimal fix); do not rewrite code yet. Focus on correctness, data integrity, module boundaries, security, cloud cost, failure behavior, tests and unnecessary complexity. Distinguish observed defects from hypotheses and unrun checks. Ask before changing anything.
```

## Emergency recovery after quota runs out

```text
The previous agent stopped without a handoff. Read AGENTS.md and the active task. Inspect git status, diff, recent commits and existing test output. Reconstruct completed vs incomplete work, record a recovery handoff in `.local/handoffs/` and propose the smallest next action. Do not reset, clean, stash or overwrite unknown changes. Continue only after identifying the safe checkpoint.
```
