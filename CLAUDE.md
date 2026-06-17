# CLAUDE.md — spring-petclinic-rest

Guidance for working in this repo. Facts here are verified against the source and a green `./mvnw verify`.

## Build / test / gates
```bash
./mvnw verify                                   # full suite + JaCoCo + Checkstyle + SpotBugs
./mvnw test -Dtest=ClassName                    # single class
./mvnw test -Dtest=ClassName#method             # single method
./mvnw spring-boot:run                           # app at http://localhost:9966/petclinic/
```
- Quality gates configured in `pom.xml`: **JaCoCo**, **Checkstyle**, **SpotBugs**, SonarCloud (CI).
- JaCoCo report: `target/site/jacoco/jacoco.xml` (XML, for Sonar — there is **no** csv).
- Measured baseline: full suite green; project coverage ≈ **85.9% instruction / 66.4% branch**.

## Architecture
- REST-only (no UI). DTOs are **generated** from `src/main/resources/openapi.yml` by the openapi-generator plugin into `target/generated-sources/openapi/...` — do **not** hand-edit generated DTOs; change the spec instead.
- Layers: `rest/controller/{v1,v2}` → `service/ClinicService` → `repository/*` (jpa / jdbc / springdatajpa backends). Entities ↔ DTOs via MapStruct `mapper/*`.
- Global error handling: `rest/advice/ExceptionControllerAdvice` maps exceptions to RFC-7807 `ProblemDetail`.

## Security model (important)
- `security/BasicAuthenticationConfig` = HTTP Basic + JDBC users/roles + `@EnableMethodSecurity`, **gated by `petclinic.security.enable`**.
  - Default (`application.properties`): **`false`** → method security NOT active.
  - Test profile (`src/test/resources/application.properties`): **`true`** → `@PreAuthorize` IS enforced in tests.
- Roles (`security/Roles`): `OWNER_ADMIN`, `VET_ADMIN`, `ADMIN`. Endpoints guard with `@PreAuthorize("hasRole(@roles.X)")`.
- Controller tests use `MockMvcBuilders.standaloneSetup(controller)` + `@WithMockUser`. `@PreAuthorize` is still enforced because the autowired controller is the security-proxied bean.

## Gotchas (learned the hard way)
- Pet `type` binds by **name** (e.g. `cat`), not numeric id — see `PetTypeFormatter` / generated binding.
- `listVets` (and similar) return **404** for an empty collection, not 200.
- A denial from `@PreAuthorize` throws `AccessDeniedException`; the global advice must map it to **403** explicitly, or the generic `Exception` handler turns it into 500. (Fixed in `rest/advice/ExceptionControllerAdvice`.)

## Conventions
- Java indentation in this repo is **4 spaces** (not tabs). Imports alphabetical within `org.springframework.*`.
- New endpoints with `@PreAuthorize` must ship with a **negative-authorization test** (wrong role → 403). Use `/authz-coverage` to audit.
