# Definition of done

A task is DONE only after the following applicable items are satisfied or explicitly marked N/A with rationale. A blocked mandatory check prevents DONE. A feature may be implemented but still be in REVIEW.

- [ ] Acceptance criteria met; scope and behavior documented.
- [ ] Implementation is coherent, idiomatic, and respects module boundaries; no unrelated changes.
- [ ] Relevant tests actually run and pass; include meaningful failure-path coverage. Record exact commands and observed results.
- [ ] Architecture is coherent: feature-oriented packaging, enforced module boundaries, justified abstractions and naming ([standards](ENGINEERING_STANDARDS.md#architecture-and-design)); mechanically checkable rules are in automated tests.
- [ ] Failure behaviour is explicit: bounded waits with documented units, transaction and isolation assumptions stated, temporary failures distinct from business conflicts, boundary and negative tests against real persistence.
- [ ] Tracked docs separate implemented from planned capabilities; API/OpenAPI contract matches observed behaviour.
- [ ] Build/format/static checks and architecture validation pass where configured.
- [ ] Contract/schema changes reviewed; migration, compatibility and rollback impact addressed.
- [ ] Security, secrets, dependency, privacy and cost checks completed where relevant.
- [ ] README/runbook/contracts/ADR updated only as needed. No invented deployment, benchmark, or test evidence.
- [ ] Diff reviewed; material security/architecture/cloud changes receive independent review when available and owner approval.
- [ ] Task state, PROJECT_STATUS and handoff updated; no dirty unrelated files or unexplained changes.
- [ ] Verification evidence recorded in the task file and `PROJECT_STATUS.md`; any private learning notes or handoffs stay in `.local/` and are never staged.

Release gate: all mandatory tasks for the slice are DONE, main has a green verified build, clean-clone startup and smoke tests work, limitations are explicit, and the owner accepts the demo. No tag until those checks pass. Cloud release additionally requires an approved plan, verified auth/TLS/network posture, cost controls, smoke test and teardown evidence. A personal reference system is not certified production-ready.
