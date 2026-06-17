# Security Scan Report

_Generated: 2026-06-17_

## Tools used

| Category | Intended tool | Status | Tool actually run |
|----------|---------------|--------|-------------------|
| SCA (vulnerable dependencies) | `trivy` | NOT INSTALLED (`which trivy` -> not found) | Fallback: `versions:display-dependency-updates` (versions-maven-plugin 2.19.1) via Maven 3.9.9 |
| Secrets | `gitleaks` | NOT INSTALLED (`which gitleaks` -> not found) | Fallback: recursive `grep` over the tree for secret patterns |

> Important caveat: Neither dedicated security scanner was available, so this report does NOT contain real CVE/vulnerability findings.
> - **SCA was limited to an outdated-dependency check.** `versions:display-dependency-updates` reports newer available versions; it does **not** assess whether the current versions are vulnerable. No CVE data was produced.
> - The secrets scan was a pattern grep, not a git-history scan with entropy detection.

## SCA findings (outdated dependencies only — not vulnerabilities)

Source: `./mvnw versions:display-dependency-updates` (BUILD SUCCESS). The project inherits `spring-boot-starter-parent:4.0.6`. Below are the project's **directly declared** dependencies that have newer versions available. These are NOT confirmed vulnerabilities — only version drift.

| Dependency | Current | Newer available | Note |
|------------|---------|-----------------|------|
| org.springframework.boot:* starters (actuator, aspectj, cache, data-jpa, jdbc, security, security-test, test, validation, webmvc) | 4.0.6 | 4.1.0 | Spring Boot minor bump; pick up transitive security fixes by upgrading the parent |
| org.springframework.boot:spring-boot-maven-plugin | 4.0.6 | 4.1.0 | Same train as parent |
| com.jayway.jsonpath:json-path | 2.10.0 | 3.0.0 | Major bump (test dependency) |
| jakarta.xml.bind:jakarta.xml.bind-api | 4.0.4 | 4.1.0-M1 | Newer is a milestone (pre-release) — do not adopt |
| org.hsqldb:hsqldb | 2.7.3 | 2.7.4 | Patch |
| org.mapstruct:mapstruct / mapstruct-processor | 1.6.3 | 1.7.0.Beta1 | Newer is a Beta — do not adopt |
| org.mockito:mockito-core | 5.20.0 | 5.23.0 | Test dependency |
| org.postgresql:postgresql | 42.7.10 | 42.7.11 | Patch |
| tools.jackson.core:jackson-core | 3.1.2 | 3.2.0 | Minor |
| tools.jackson.core:jackson-databind | 3.1.2 | 3.2.0 | Minor |

(The plugin also listed many BOM-managed transitive libraries with newer versions; those are dependency-management entries, not pulled in unless referenced, so they are excluded as noise.)

**No HIGH/CRITICAL vulnerabilities were identified, because no vulnerability scanner ran.** The result here cannot confirm absence of vulnerabilities — it only shows version currency.

## Secrets findings

Source: recursive `grep` for private keys, `password=`, API tokens, AWS keys, GitHub/Slack tokens (excluding `target/` and `.git/`).

| Match | File:line | Verdict |
|-------|-----------|---------|
| `MYSQL_PASSWORD=petclinic`, `POSTGRES_PASSWORD=petclinic`, `MYSQL_ALLOW_EMPTY_PASSWORD=true` | docker-compose.yml | Noise — documented local-dev defaults for throwaway DB containers |
| `spring.datasource.password=${MYSQL_PASS:petclinic}` | src/main/resources/application-mysql.properties:5 | Noise — env-var with documented dev default fallback |
| `spring.datasource.password=${POSTGRES_PASS:petclinic}` | src/main/resources/application-postgres.properties:4 | Noise — env-var with documented dev default fallback |
| `spring.datasource.password=` (empty) | application-h2.properties:6, application-hsqldb.properties:6 | Noise — H2/HSQLDB in-memory DB, no real credential |
| `this.password = password;` | src/main/java/.../model/User.java:46 | Noise — field assignment, not a hardcoded secret |
| `UPDATE users SET password=:password ...` | src/main/java/.../repository/jdbc/JdbcUserRepositoryImpl.java:41 | Noise — parameterized SQL, no literal secret |

Additional checks (all clean / no matches):
- No private keys (`-----BEGIN ... PRIVATE KEY-----`) anywhere in the tree.
- No AWS access keys (`AKIA...`), GitHub tokens (`ghp_...`), or Slack tokens (`xox...`).
- No `*.pem`, `*.key`, `*.p12`, `*.jks` files in git history.

**No real secrets found.** The documented `petclinic`/`petclinic` dev credentials and the empty H2 in-memory DB password are expected and are NOT findings.

## Recommended actions (ranked)

1. **Install and run a real SCA scanner** (`trivy fs --scanners vuln` or OWASP Dependency-Check) before relying on this report. The current run cannot confirm the absence of vulnerable dependencies — only Spring Boot patch currency. This is the single most important action.
2. **Plan a Spring Boot 4.0.6 -> 4.1.0 upgrade** for the parent (and matching `spring-boot-maven-plugin`). Minor-version bumps on the Spring Boot train are the usual delivery vehicle for security patches in transitive libraries.
3. Apply low-risk patch bumps: `org.postgresql:postgresql` 42.7.10 -> 42.7.11 and `org.hsqldb:hsqldb` 2.7.3 -> 2.7.4.
4. Defer/avoid pre-release upgrades flagged by the tool: `jakarta.xml.bind-api` 4.1.0-M1 (milestone) and `mapstruct` 1.7.0.Beta1 (beta) — not production-ready.
5. Install `gitleaks` and run a full git-history secret scan to supplement the surface-level grep performed here.
6. (Hygiene, not a vulnerability) Ensure production deployments override `MYSQL_PASS` / `POSTGRES_PASS` env vars rather than relying on the `petclinic` default fallback in `application-mysql.properties` / `application-postgres.properties`.

## Summary

- HIGH/CRITICAL vulnerabilities: **not assessed** (no SCA scanner installed; fallback only checks version currency).
- Secrets: **0 real findings**; all 6 grep matches are documented dev defaults or non-secret code.

## Triage decision (this PR)

- **Spring Boot 4.0.6 → 4.1.0 drift — consciously WAIVED for this PR.** A framework minor bump changes the
  dependency surface and risks unrelated breakage; it belongs in a dedicated dependency-update PR with its own
  full `verify`, not bundled into a focused security-semantics fix (SEC-001). Tracked as follow-up #2 above.
- **Real action taken instead:** the actionable gap this scan exposed is that **no SCA scanner runs in CI**.
  This PR adds an enforced authorization-coverage gate (`ci/check-authz-coverage.sh` + `.github/workflows/aidlc-gates.yml`);
  wiring `trivy`/OWASP Dependency-Check into that workflow is the recommended next gate (follow-up #1).
- **Secrets:** nothing to fix — 0 real findings.
