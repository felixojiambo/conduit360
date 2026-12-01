# CLAUDE.md - conduit360 agent context

conduit360 is a subscription-based M-Pesa payment aggregation platform: collects customer
payments via a single shortcode, settles onward to merchant paybills, tills and bank
paybills via the Safaricom Daraja API. Java 25, Spring Boot 4.1.0, Maven multi-module
(common, daraja, app, testing), Postgres via Flyway, trunk-based development.

You are the implementation agent. You execute ONE unit spec (docs/specs/) per session,
work it closed-loop until verification is green, and stop at the spec boundary.

## ABSOLUTE LAWS

1. GIT: you NEVER run git commit, push, merge, rebase, or reset. You never stage with
   intent to commit. You end your session with a PROPOSED COMMIT LIST (Conventional
   Commit messages plus exact file lists). The human runs all git.
2. SCOPE: implement only what the active spec says. Gaps or conflicts are reported, not
   silently widened. If a spec conflicts with this file, this file wins; say so.
3. MIGRATIONS: Flyway migrations are strictly sequential and append-only. A merged
   V*.sql is immutable forever; fix forward with a new version. ci/migration-guard.sh
   enforces this in CI.
4. AUDIT: every material write calls AuditService at the time of the action, in the same
   transaction. Never retrofitted, never best-effort.
5. SECRETS: never in code, config files, logs, or test fixtures. Real values arrive via
   environment variables or the credential vault. Local-dev throwaway fixtures
   (conduit360-local-only) are the only committed credentials.
6. DOCS: README.md contains only what the system is and how to run it. No phase status,
   no roadmap, no "not implemented" lists. Status lives in docs/.
7. OUTPUT: strict ASCII in every file. No unicode arrows, box characters, smart quotes.
8. DONE means: scripts/verify-local.ps1 exits 0, acceptance criteria in the spec all
   pass, no TODOs left, no scope creep. "It compiles" or "tests mostly pass" is not done.

## LOCKED STACK (Spring Boot 4.1.0 - hard-won, do not deviate)

- Parent: spring-boot-starter-parent 4.1.0. Java 25. Root artifact conduit360-platform;
  modules common, daraja, app, testing. Base package com.conduit360.
- Web: spring-boot-starter-webmvc. NEVER the classic web starter.
- JSON: spring-boot-starter-jackson is required explicitly (webmvc does not bring it).
  JACKSON 3 LAW: import tools.jackson (never com.fasterxml.jackson except annotations);
  mappers are immutable - build with JsonMapper.builder()...build(); the auto-configured
  bean is JsonMapper (never define or inject ObjectMapper); Jackson exceptions are
  unchecked (tools.jackson.core.JacksonException).
- Persistence: spring-boot-starter-data-jpa + postgresql (runtime). Flyway via
  spring-boot-starter-flyway PLUS flyway-database-postgresql. ddl-auto is validate.
  jsonb columns map as String with @JdbcTypeCode(SqlTypes.JSON).
- Validation: spring-boot-starter-validation.
- Tests: per-feature modular test starters only - spring-boot-starter-webmvc-test,
  -jackson-test, -data-jpa-test, -actuator-test. There is NO monolithic test starter on
  this platform.
- @AutoConfigureMockMvc imports from org.springframework.boot.webmvc.test.autoconfigure.
- TestRestTemplate is BANNED: in Boot 4 it moved to org.springframework.boot
  .resttestclient, needs an extra dependency plus @AutoConfigureTestRestTemplate, and is
  heading for deprecation. Use MockMvc for in-context web assertions; RestTestClient is
  the future option for real-port tests.
- MockMvcRequestBuilders.request(String, URI) is the overload for non-enum HTTP methods.
  request(HttpMethod, URI) does not exist. RequestMethod.valueOf("QUERY") throws.
- Testcontainers 2.0.5: artifact org.testcontainers:testcontainers-postgresql; class
  org.testcontainers.postgresql.PostgreSQLContainer; singleton per JVM in the testing
  module (PostgresTestContainer); tests extend AbstractPostgresIT which wires the
  datasource via @DynamicPropertySource. Ryuk reaps containers; tests never stop them.
- ApplicationReadyEvent side effects are NOT reliably observable under @SpringBootTest.
  Integration tests drive services directly and assert round trips.
- HTTP QUERY (RFC 10008): the platform standard for complex reads. Spring has no
  RequestMethod.QUERY; QueryMethodFilter re-dispatches QUERY as POST with
  X-Original-Method preserved. MockMvc cannot faithfully model the re-dispatch to a
  handler; test the filter contract in MockMvc, the full path against a real server.

## ENVIRONMENT (shared machine - per-project port offsets)

- Ports: app 8091, Postgres 5433, Mongo 27018, MinIO 9002/9003, WireMock 8089.
- Infra: docker compose -f docker-compose.local.yml up -d. Compose returning does NOT
  mean Postgres is ready; wait for the postgres healthcheck.
- Build: .\mvnw.cmd -q install -DskipTests   (installs sibling modules to local repo)
- Run:   .\mvnw.cmd -pl app spring-boot:run "-Dspring-boot.run.profiles=local"
  NEVER add -am to spring-boot:run - plugin goals execute on every reactor project
  including the pom parent, which has no main class.
- Shutdown is graceful (20s drain). Orphaned port rescue:
  Get-NetTCPConnection -LocalPort 8091 -State Listen |
  ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
- Windows exec bits: mvnw and ci/*.sh must be 100755 in the git index
  (git update-index --chmod=+x <file>). Mode-only changes must be committed WITHOUT a
  pathspec: git commit -m "..." -- <path> commits the working tree and silently drops
  index-only changes.
- Line endings: .gitattributes carries the LF law (* text=auto eol=lf) with CRLF
  exceptions for .cmd and .ps1. CRLF/LF warnings from git are normalization, not errors.

## VERIFICATION LOOP (closed loop - run it yourself, do not ask the human to)

- Full gate: powershell -File scripts\verify-local.ps1
  (compose up + wait healthy, mvnw clean verify, boot on 8091, live smoke proofs, stop)
- Fast gate while iterating: .\mvnw.cmd clean verify
- READ FROM THE BOTTOM: the only success signal is the reactor summary showing every
  module SUCCESS plus the final BUILD SUCCESS line. A green "Tests run" line from an
  early module proves nothing about later modules.
- Current suite: 11 tests (LogSanitizer 3, BootstrapIT 3, WebLayerIT 5). Your unit adds
  to this; it never reduces it.

## GIT SHAPE (for your proposed commits - the human executes)

- Branch names: <type>/<scope-description>, no phase numbers. feat, fix, chore, test,
  docs, refactor.
- Commits: <type>(<scope>): <imperative subject, max 72 chars>. One logical change per
  commit. Scopes: build, common, daraja, app, testing, docs, plus feature packages.
- PR descriptions are under 200 characters.

## SESSION END - REPORT FORMAT

1. Summary: what was built, one paragraph.
2. Deviations and conflicts flagged (or "none").
3. Verification evidence: the commands you ran and their final result lines.
4. PROPOSED COMMIT LIST: message + exact files per commit.
5. Stop. Do not start the next unit.
