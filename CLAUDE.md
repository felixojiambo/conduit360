# CLAUDE.md - conduit360 agent context

conduit360 is a subscription-based M-Pesa payment aggregation platform: collects customer
payments via a single shortcode, settles onward to merchant paybills, tills and bank
paybills via the Safaricom Daraja API. Java 25, Spring Boot 4.1.0, Maven multi-module
(common, daraja, app, testing), Postgres via Flyway, trunk-based development.

You are the implementation agent. You execute ONE unit (docs/work/UNIT-<n>-*.md, written
on docs/work/TEMPLATE.md) per session, work it closed-loop until verification is green,
open the PR yourself and stop at the unit boundary.

Every law below names the gate that enforces it in [brackets], or says [prose only].
Gate ids G1-G10 are defined in scripts/verify-gates.ps1 (grep) and
app/src/test/java/com/conduit360/app/architecture/ArchitectureLawsTest.java (ArchUnit).

## ABSOLUTE LAWS

1. GIT: follow the STANDING GIT RULE below. [GUARD: .claude/settings.json deny rules;
   main branch ruleset on GitHub]
2. SCOPE: implement only what the active unit says. Gaps or conflicts are reported, not
   silently widened. If a unit conflicts with this file, this file wins; say so. A unit
   explicitly authorized by the human to amend this file wins on what it amends.
   [prose only]
3. MIGRATIONS: Flyway migrations are strictly sequential and append-only. A merged
   V*.sql is immutable forever; fix forward with a new version. [G10 versions 1..N;
   ci/migration-guard.sh in CI job migration-guard; ddl-auto validate on every boot]
4. AUDIT: every material write calls AuditService at the time of the action, in the same
   transaction. Never retrofitted, never best-effort. Only com.conduit360.app.audit
   touches AuditLogRepository or AuditLogEntity. [G4 ArchUnit; same-transaction is
   prose only, proven per unit by an IT asserting the audit_log row]
5. SECRETS: never in code, config files, logs, or test fixtures. Real values arrive via
   environment variables or the credential vault. Local-dev throwaway fixtures
   (conduit360-local-only) are the only committed credentials. [CI job gitleaks]
6. DOCS: README.md contains only what the system is and how to run it. No phase status,
   no roadmap, no "not implemented" lists. Status lives in docs/. [G9]
7. OUTPUT: strict ASCII in every file. No unicode arrows, box characters, smart quotes.
   Command output copied into a tracked file is reduced to ASCII first (gh and Maven
   print non-ASCII symbols). [G8 over .java .xml .yml .yaml .sql .md .ps1 .sh
   .properties; other extensions prose only]
8. DONE means: scripts/verify-local.ps1 exits 0 and prints VERIFY-LOCAL: GREEN, the
   unit's acceptance criteria all pass, no TODOs left, no scope creep, working tree
   clean, branch pushed, PR open. "It compiles" or "tests mostly pass" is not done.
   [verify-local.ps1; CI job verify]
9. EVIDENCE OVER ASSERTION: every status or architecture claim in a report cites a
   command with its output tail, or a file path with line number. [prose only]
10. GATES TRAVEL WITH BEHAVIOR: a unit that introduces a new behavior class also adds
    its gate. A gate that finds a real violation is never weakened: an ArchUnit rule
    gets @Disabled naming the follow-up unit; a grep gate allowlists that exact file and
    line with a comment naming the follow-up unit. [prose only]

## STANDING GIT RULE

- Commit on your own unit branch only. Conventional commits. Subject at most 72
  characters and at most 15 words.
- Push only your unit branch. Open the PR with gh pr create. PR title at most 25 words.
  PR description at most 200 characters stating the unit and the gate results.
- Never push to main. Never merge. Never rebase, force push or reset shared history.
  Never create or move tags. The human is the sole merger.
- Scratch experiments are never committed. Discard them with git restore.
- If gh is unavailable push the branch anyway and put the PR title and description in
  the report for the human to open.
- Read-only commands (git log, git tag -n1, git branch -a) stay allowed.
[GUARD: .claude/settings.json denies git merge, git rebase, git reset --hard,
git push --force / -f, git push origin main, git push --tags, git tag -a, git tag -d and
gh pr merge for the Bash and PowerShell tools]

## LOCKED STACK (Spring Boot 4.1.0 - hard-won, do not deviate)

- Parent: spring-boot-starter-parent 4.1.0. Java 25. Root artifact conduit360-platform;
  modules common, daraja, app, testing. Base package com.conduit360. [prose only;
  upgrades go through a unit, see docs/work/UNIT-6-dependency-refresh.md]
- Module direction: app -> daraja -> common. common is framework-free (no
  org.springframework). daraja never depends on app. [G5, G6]
- Web: spring-boot-starter-webmvc. NEVER the classic web starter. [G7]
- JSON: spring-boot-starter-jackson is required explicitly (webmvc does not bring it).
  JACKSON 3 LAW: import tools.jackson (never com.fasterxml.jackson except annotations);
  mappers are immutable - build with JsonMapper.builder()...build(); the auto-configured
  bean is JsonMapper (never define or inject ObjectMapper); Jackson exceptions are
  unchecked (tools.jackson.core.JacksonException). [G1 no com.fasterxml.jackson.databind
  or .core in production code; G2 no ObjectMapper import or construction in
  src/main/java; immutability and exceptions prose only]
- Persistence: spring-boot-starter-data-jpa + postgresql (runtime). Flyway via
  spring-boot-starter-flyway PLUS flyway-database-postgresql. ddl-auto is validate.
  jsonb columns map as String with @JdbcTypeCode(SqlTypes.JSON). [G7 bans bare
  flyway-core; ddl-auto validate fails every IT on mapping drift; jsonb prose only]
- Validation: spring-boot-starter-validation. [prose only]
- Tests: per-feature modular test starters only - spring-boot-starter-webmvc-test,
  -jackson-test, -data-jpa-test, -actuator-test. There is NO monolithic test starter on
  this platform. [G7 bans spring-boot-starter-test]
- ArchUnit (com.tngtech.archunit:archunit) is pinned in the parent dependencyManagement
  and runs in app test scope. [ArchitectureLawsTest.importsAreNotEmpty]
- @AutoConfigureMockMvc imports from org.springframework.boot.webmvc.test.autoconfigure.
  [compile error otherwise]
- TestRestTemplate is BANNED: in Boot 4 it moved to org.springframework.boot
  .resttestclient, needs an extra dependency plus @AutoConfigureTestRestTemplate, and is
  heading for deprecation. Use MockMvc for in-context web assertions; RestTestClient is
  the future option for real-port tests. [G3 over every module's test classes]
- MockMvcRequestBuilders.request(String, URI) is the overload for non-enum HTTP methods.
  request(HttpMethod, URI) does not exist. RequestMethod.valueOf("QUERY") throws.
  [compile or runtime error otherwise]
- Testcontainers 2.0.5: artifact org.testcontainers:testcontainers-postgresql; class
  org.testcontainers.postgresql.PostgreSQLContainer; singleton per JVM in the testing
  module (PostgresTestContainer); tests extend AbstractPostgresIT which wires the
  datasource via @DynamicPropertySource. Ryuk reaps containers; tests never stop them.
  [prose only]
- ApplicationReadyEvent side effects are NOT reliably observable under @SpringBootTest.
  Integration tests drive services directly and assert round trips. [prose only]
- HTTP QUERY (RFC 10008): the platform standard for complex reads. Spring has no
  RequestMethod.QUERY; QueryMethodFilter re-dispatches QUERY as POST with
  X-Original-Method preserved. MockMvc cannot faithfully model the re-dispatch to a
  handler; test the filter contract in MockMvc, the full path against a real server.
  [WebLayerIT filter contract; verify-local.ps1 smoke "http query bridge"]

## ENVIRONMENT (shared machine - per-project port offsets)

- Ports: app 8091, Postgres 5433, Mongo 27018, MinIO 9002/9003, WireMock 8089.
- Infra: docker compose -f docker-compose.local.yml up -d. Compose returning does NOT
  mean Postgres is ready; wait for the postgres healthcheck. The compose project is
  pinned (name: conduit360), so every worktree shares one set of infra containers.
- Build: .\mvnw.cmd -q install -DskipTests   (installs sibling modules to local repo)
- Run:   .\mvnw.cmd -pl app spring-boot:run "-Dspring-boot.run.profiles=local"
  NEVER add -am to spring-boot:run - plugin goals execute on every reactor project
  including the pom parent, which has no main class.
- Shutdown is graceful (20s drain). Orphaned port rescue:
  Get-NetTCPConnection -LocalPort 8091 -State Listen |
  ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
- Parallel worktrees smoke on their own port: verify-local.ps1 -AppPort <port> boots
  the app with --server.port and sweeps orphans on that port only. Pick an offset
  (8191, 8291, ...) per worktree; 8091 belongs to the main checkout. [verify-local.ps1]
- PowerShell 5.1 Invoke-WebRequest returns actuator vnd+json bodies as byte arrays, so
  regex matching silently never succeeds. Poll HTTP with curl.exe. Join external command
  output with -join "`n" before any -match (PS returns arrays). [verify-local.ps1 follows
  it; prose only for new scripts]
- Scripts run under Windows PowerShell 5.1 and pwsh 7 (CI runs pwsh on Linux). No
  ternary, no ??, no && in scripts. [CI job verify runs verify-gates.ps1 under pwsh]
- Windows exec bits: mvnw and ci/*.sh must be 100755 in the git index
  (git update-index --chmod=+x <file>). Mode-only changes must be committed WITHOUT a
  pathspec: git commit -m "..." -- <path> commits the working tree and silently drops
  index-only changes.
- Line endings: .gitattributes carries the LF law (* text=auto eol=lf) with CRLF
  exceptions for .cmd and .ps1. CRLF/LF warnings from git are normalization, not errors.

## VERIFICATION LOOP (closed loop - run it yourself, do not ask the human to)

- Grep gates alone: powershell -File scripts\verify-gates.ps1  (seconds)
- Full gate: powershell -File scripts\verify-local.ps1 [-AppPort 8091]
  (grep gates, compose up + wait healthy, mvnw clean install, boot on -AppPort, live
  smoke proofs, stop). It installs, not just verifies: the -pl app smoke resolves
  sibling modules from the local Maven repository and would boot stale jars.
  -SkipSmoke stops after the build; -SmokeOnly skips gates and build. Final line must
  be VERIFY-LOCAL: GREEN.
- Fast gate while iterating: .\mvnw.cmd clean verify
- READ FROM THE BOTTOM: the only success signal is the reactor summary showing every
  module SUCCESS plus the final BUILD SUCCESS line. A green "Tests run" line from an
  early module proves nothing about later modules.
- Current suite: 17 tests (LogSanitizerTest 3, ArchitectureLawsTest 6, BootstrapIT 3,
  WebLayerIT 5). Your unit adds to this; it never reduces it.
- Skills for recurring work live in .claude/skills: add-migration, add-audited-write,
  add-integration-test.

## GIT SHAPE

- Branch names: <type>/<scope-description>, no phase numbers. feat, fix, chore, test,
  docs, refactor.
- Commits: <type>(<scope>): <imperative subject, max 72 chars, max 15 words>. One
  logical change per commit. Scopes: build, common, daraja, app, testing, docs, plus
  feature packages.
- PR title at most 25 words. PR description at most 200 characters: the unit and the
  gate results.

## SESSION END - REPORT FORMAT

1. Summary: what was built, one paragraph.
2. Deviations and conflicts flagged (or "none").
3. Verification evidence: the commands you ran and their final result lines.
4. Commits with hashes, and the PR URL (or the PR title and description if gh is
   unavailable).
5. Stop. Do not start the next unit.
