# AIDLC Engineer Self-Proof Exercise — spring-petclinic-rest

**Candidate:** Jayachandran Murugesh
**Repository:** https://github.com/spring-petclinic/spring-petclinic-rest
**Branch:** `fix/access-denied-returns-403` (commit `aabf40e`)

> Every number below is measured. Reproduce: `./mvnw verify` (full suite + JaCoCo),
> or `./mvnw test -Dtest=AccessDeniedAuthorizationTest`.

---

## 1. Repository Selected

| Item | Response |
|---|---|
| **GitHub URL** | https://github.com/spring-petclinic/spring-petclinic-rest |
| **Stack** | Java, **Spring Boot 4.0.6**, Spring MVC REST, **Spring Security** (method security), MapStruct DTO mappers, **OpenAPI-generated** API interfaces, Spring Data JPA (JPA/JDBC/Spring-Data backends), springdoc, **JaCoCo + Checkstyle + SpotBugs + SonarCloud**. |
| **Why this repo** | A real REST backend (no toy UI): authentication/authorization, DTO mapping, API versioning (v1/v2), exception advice, and an actual quality-gate pipeline. That surface lets the AIDLC loop demonstrate security and testing judgment, not just cosmetic edits. |

## 2. Codebase Understanding

A veterinary-clinic REST API: `/api/owners|pets|vets|visits|pettypes|specialties|users`, plus paginated `v2` variants. Controllers (`rest/controller/v1`,`v2`) call a `ClinicService` over Spring Data repositories; entities map to generated DTOs via MapStruct (`mapper/`); a global `@ControllerAdvice` (`rest/advice/ExceptionControllerAdvice`) maps exceptions to `ProblemDetail`. Security (`security/BasicAuthenticationConfig`) is HTTP Basic + JDBC users/roles with `@EnableMethodSecurity`, gated behind `petclinic.security.enable` (**default false**, but **true** in the test profile). Roles: `OWNER_ADMIN`, `VET_ADMIN`, `ADMIN`; endpoints guard with `@PreAuthorize("hasRole(@roles.X)")`.

**Build/test:** `./mvnw verify`. **Baseline before my change:** full suite green, JaCoCo ~85.9% instruction.

**Gap found:** every controller carries `@PreAuthorize`, but **no test ever exercises a denial** — all existing tests use the *correct* role. So authorization was asserted by annotations yet completely unverified.

## 3. Improvement Implemented

| Area | Response |
|---|---|
| **What** | Fixed authorization denials returning **HTTP 500 instead of 403**, and added the missing authorization tests. |
| **Why it matters** | An authenticated user hitting an endpoint their role can't access got `500 Internal Server Error`. Wrong semantics (should be `403`), misleads clients, and pollutes error dashboards/alerting with fake "server errors" that mask real authz events. Root cause: the global `@ExceptionHandler(Exception.class)` caught Spring Security's `AccessDeniedException` first (the advice runs inside the DispatcherServlet, ahead of Security's `ExceptionTranslationFilter`), so the denial never became a 403 — in production, not just tests. |
| **How I found it** | Wrote a throwaway **probe test** (authenticated with the wrong role) and observed the status: **500**. That empirically proved both that `@PreAuthorize` *is* enforced and that the advice mis-maps the denial. |
| **Files changed** | `rest/advice/ExceptionControllerAdvice.java` (+ `@ExceptionHandler(AccessDeniedException.class)` → 403 `ProblemDetail`, WARN log, no stack trace, role-agnostic message); new `rest/controller/AccessDeniedAuthorizationTest.java`. |
| **How Claude Code helped** | An Explore agent mapped the security model and surfaced the "authorization never tested" gap; I then verified each claim against the source before acting. |
| **What I verified manually** | That the advice (not Security's filter) was swallowing the exception; that the specific handler out-prioritizes the generic one; that no existing test asserted 500-on-denial (so no regression); and corrected my own test assumptions against real behaviour (`listVets` returns 404 on an empty list; pets bind by type *name*). |

## 4. Testing Evidence

| Area | Response |
|---|---|
| **Tests added** | `AccessDeniedAuthorizationTest` — 4 methods: wrong-role→**403** and correct-role→**2xx** for an owner endpoint and a vet endpoint (cross-role: `VET_ADMIN` on owner routes, `OWNER_ADMIN` on vet routes). |
| **Command** | `./mvnw verify` |
| **Result** | **242 tests, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS.** (The 4 new tests are the delta over the pre-existing 238; the two `*Forbidden` tests fail against the old code — confirmed via the probe returning 500 — and pass after the fix.) JaCoCo project total: **85.9% instruction / 66.4% branch / 85.5% line**. |
| **Gaps remaining** | Negative-authz tests added for owner+vet only (pattern extends to the other controllers); no test asserts `401` for unauthenticated access (Basic-auth entry point handles that at the filter layer, before the advice). |

## 5. Quality, Security, and Risk Review

| Area | Response |
|---|---|
| **Code quality** | Reviewed the 21-line diff across correctness / removed-behaviour / cross-file / conventions angles. No correctness bugs. Applied two cleanups found in review: import ordering, and a redundant service stub in the wrong-role test (service is unreachable once access is denied). |
| **Security** | Improvement *is* the security fix. The 403 body is a generic message — it deliberately does **not** disclose which role is required (no authz-model leak). Denials log at WARN without a stack trace. |
| **Dependency/config** | No new dependencies (`spring-security` already present). No config changes. |
| **Performance/reliability** | None — one extra `@ExceptionHandler` on an error path. |
| **Risks still open** | The generic `@ExceptionHandler(Exception.class)` still logs full stack traces at ERROR (acceptable for true 500s, but worth a future audit for sensitive data); negative-authz coverage not yet exhaustive across all controllers. |

## 6. Release-Readiness Note

| Area | Response |
|---|---|
| **Change summary** | Map `AccessDeniedException` → `403 Forbidden` in the global advice; add authorization tests. |
| **Build status** | `./mvnw verify` → **BUILD SUCCESS** (tests, JaCoCo, Checkstyle, SpotBugs). |
| **Test status** | **242 / 0 failures / 0 skipped**; 4 new authorization tests. |
| **Security/quality** | Correct authz semantics; no info leak; no new deps. |
| **Observability impact** | Positive — authorization denials stop appearing as `500`s in error metrics; logged distinctly at WARN. |
| **Rollback** | Revert the single commit; no schema/config/migration. Low risk. |
| **Human review required** | Confirm 403 (vs returning 404 to hide resource existence) matches the API's disclosure policy; decide whether to extend negative-authz tests to all controllers before release. |

## 7. Reflection

- **Where Claude Code helped most:** breadth-first comprehension of an unfamiliar codebase (the Explore agent located the security model and the untested-authorization gap fast), and running the quality gates.
- **Where it was weak:** my first tests carried wrong assumptions about runtime behaviour (empty `listVets` → 404; pet type binds by name) — the build, not the model's confidence, corrected them.
- **How I validated:** a probe test to establish ground truth (denial = 500), then `./mvnw verify` for the full suite + coverage; I treated the green build as the source of truth.
- **Automate for 100 engineers:** a CI check that every `@PreAuthorize`-annotated endpoint has at least one negative-authz test, and an architecture test asserting the advice maps `AccessDeniedException` → 403 (so a future generic handler can't silently re-swallow it).
- **AIDLC gates before merge:** Checkstyle → SpotBugs → tests → JaCoCo threshold → the two checks above → human review. All but the last two already exist in this repo.
