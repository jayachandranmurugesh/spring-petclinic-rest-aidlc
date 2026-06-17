# AIDLC Artifacts — where each capability lives

This change was produced spec-first with durable artifacts, not ad-hoc edits. Each AIDLC capability
maps to a concrete, inspectable file.

| Capability | Artifact | Path |
|---|---|---|
| **Spec doc** | The spec the change implements (problem, evidence, acceptance criteria, test plan, gates, rollback) | `specs/access-denied-403.md` |
| **Context engineering** | Verified architecture / build / security facts + gotchas, loaded every session | `CLAUDE.md` |
| **Skills** | `aidlc-gates` (quality-gate runner) and `authz-coverage` (negative-authz audit accelerator) | `.claude/commands/aidlc-gates.md`, `.claude/commands/authz-coverage.md` |
| **Config** | Repo-scoped, checked-in permissions (gates + skills allowed; destructive ops denied) | `.claude/settings.json` |
| **Agents** | An **Explore** agent mapped the security model and surfaced the "authorization never tested" gap; its findings were distilled into `CLAUDE.md` and the spec (agents are ephemeral; their value is persisted here) | (run-time; output → `CLAUDE.md` + spec) |
| **Memory** | Durable cross-session facts: working style, project direction, and this verified improvement | `~/.claude/projects/.../memory/{user-working-style,aidlc-assessment-project,petclinic-rest-improvement}.md` (+ `MEMORY.md` index) |
| **Verify** | `./mvnw verify` (full suite + JaCoCo + Checkstyle + SpotBugs) — measured 242 tests / 0 fail | via `/aidlc-gates` |
| **Review** | `/code-review` over the diff; two cleanups applied (import order, redundant stub) | commit `aabf40e` |

## The AIDLC loop used here
1. **Context** — `CLAUDE.md` + Explore agent mapped an unfamiliar codebase.
2. **Spec** — `specs/access-denied-403.md` defined the problem and acceptance criteria *before* the fix.
3. **Probe** — a throwaway test established ground truth (denial = 500).
4. **Implement** — minimal handler change in `ExceptionControllerAdvice`.
5. **Test** — `AccessDeniedAuthorizationTest` pins 403 (fails on old code, passes on new).
6. **Review** — `/code-review`; cleanups applied.
7. **Gates** — `/aidlc-gates` (`./mvnw verify`) green.
8. **Memory** — outcome saved for future sessions.

## Reusing the accelerators
- `/aidlc-gates` — run all quality gates and get a pass/fail table.
- `/authz-coverage` — list `@PreAuthorize` endpoints and flag those lacking a negative-authz test
  (the repeatable check that would have caught SEC-001 in CI).
