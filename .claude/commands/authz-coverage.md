# authz-coverage

Engineering accelerator: audit which `@PreAuthorize`-guarded endpoints have a **negative-authorization
test** (wrong role → 403). Catches the class of gap behind spec SEC-001 (authorization asserted by
annotations but never tested).

Working directory: `/Users/jayachandranmurugesh/myprojects/spring-petclinic-rest`

Steps:

1. **Enumerate guarded endpoints.** For each controller under
   `src/main/java/.../rest/controller/{v1,v2}`, list every handler method annotated (directly or via
   class) with `@PreAuthorize`, and the role it requires:
   `grep -rn "@PreAuthorize" src/main/java/.../rest/controller`

2. **Find negative-authz tests.** A negative-authz test is one that drives an endpoint with
   `@WithMockUser(roles = <a role the endpoint does NOT allow>)` and asserts `status().isForbidden()`.
   Scan `src/test/.../rest/controller/*.java` for `isForbidden()` + `@WithMockUser` pairings and map
   them to controllers/paths.

3. **Report a checklist** — one row per controller:

   | Controller | Required role(s) | Negative-authz test? | Where |
   |---|---|---|---|
   | OwnerRestControllerV1 | OWNER_ADMIN | ✅ | AccessDeniedAuthorizationTest |
   | ... | ... | ❌ | — |

4. **Output the gap list**: controllers with `@PreAuthorize` but no negative-authz test. These are the
   follow-ups for spec SEC-001. Do not modify code unless asked; this is an audit.

Known state at last run: owner + vet covered by `AccessDeniedAuthorizationTest`; pets, visits, pettypes,
specialties, users, and both v2 controllers are **not** yet covered.
