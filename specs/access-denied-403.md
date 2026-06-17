# Spec: Authorization denials must return 403, not 500

**ID:** SEC-001  **Status:** Implemented (`fix/access-denied-returns-403`, commit `aabf40e`)
**Owner:** Jayachandran Murugesh

## Problem
Endpoints are guarded with `@PreAuthorize("hasRole(@roles.X)")`. When an authenticated user
calls an endpoint their role does not permit, Spring Security throws `AccessDeniedException`.
The global `@ControllerAdvice` (`ExceptionControllerAdvice`) only had a generic
`@ExceptionHandler(Exception.class)` returning **500**, which catches the denial (the advice
runs inside the DispatcherServlet, before Spring Security's `ExceptionTranslationFilter` can
translate it). Result: **authorization failures surface as `500 Internal Server Error`.**

## Evidence (how the bug was proven)
A probe test authenticated as `VET_ADMIN` and called an `OWNER_ADMIN`-only endpoint
(`GET /api/owners/1`). Observed status: **500**. This proved both that `@PreAuthorize` *is*
enforced in the test setup, and that the advice mis-maps the denial.

## Why it matters
- Wrong REST semantics: a permission failure is `403`, not a server error.
- Misleads clients and corrupts error dashboards/alerting (real authz denials hide as "5xx").
- Pre-existing tests never caught it: all use the *correct* role (no negative-authz coverage).

## Scope
- IN: add an `AccessDeniedException` → `403 ProblemDetail` handler; add authorization tests.
- OUT: changing the security config, role model, or per-resource `404`-vs-`403` disclosure policy.

## Acceptance criteria
1. Authenticated user with the wrong role on a guarded endpoint receives **403**.
2. The 403 body is RFC-7807 `ProblemDetail` with a **role-agnostic** message (no disclosure of the required role).
3. Correct-role requests are **unchanged** (still 2xx).
4. Denials are logged at **WARN** without a stack trace; true 500s remain ERROR.
5. Full suite green; no regression in the 238 pre-existing tests.

## Test plan
`AccessDeniedAuthorizationTest`:
- `getOwnerWithWrongRoleIsForbidden` (VET_ADMIN → /api/owners/1) ⇒ 403 + generic detail.
- `listVetsWithWrongRoleIsForbidden` (OWNER_ADMIN → /api/vets) ⇒ 403 + generic detail.
- `getOwnerWithCorrectRoleIsOk`, `listVetsWithCorrectRoleIsOk` ⇒ 2xx (no regression).

## Quality gates (must pass before merge)
Checkstyle → SpotBugs → tests → JaCoCo → `/authz-coverage` clean for changed controllers → human review.
Run with `/aidlc-gates`.

## Rollback
Revert the single commit. No schema/config/migration. Low risk.

## Verified result
`./mvnw verify` → **242 tests, 0 failures, 0 skipped, BUILD SUCCESS**; coverage 85.9% instr / 66.4% branch.

## Follow-ups
- Extend negative-authz tests to pets, visits, pettypes, specialties, users, v2 (track via `/authz-coverage`).
- Audit the generic 500 handler for sensitive data in ERROR logs/stack traces.
