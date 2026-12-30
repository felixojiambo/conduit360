# UNIT-0 harness alignment and state audit

You are the implementation agent for conduit360. Execute this unit on a new branch
`chore/harness-alignment` cut from an up to date `main`. The human authorized this unit
to amend CLAUDE.md. Where CLAUDE.md and this unit disagree on git behavior this unit wins.
This unit is committed as `docs/work/UNIT-0-harness-alignment.md` if it is not there yet.

## GOAL

conduit360 has been idle since August 2026. Establish an evidence-cited picture of the
repo as it stands today. Then bring the harness to the platform standard so every later
unit can be delegated to an agent that verifies its own output. This unit changes
context, gates, scripts, CI and docs only. It changes no production behavior.

## SOURCES

Read these before writing anything. They hold the rules. Do not invent new ones.

- `CLAUDE.md`, `scripts/verify-local.ps1` and `docs/specs/credential-vault.md` wherever
  they exist. Check `main`, every local and remote branch and untracked files.
- The status and flag inventory docs under `docs/` wherever they landed
- `ci/migration-guard.sh` and `.github/workflows/ci.yml`
- The test suites in `common` and `app`. They encode the conventions.
- `git log`, `git branch -a`, `git tag -n1` and `gh pr list --state all`

## STANDING GIT RULE

- Commit on your own unit branch only. Conventional commits. Subject at most 72
  characters and at most 15 words.
- Push only your unit branch. Open the PR with `gh pr create`. PR title at most 25
  words. PR description at most 200 characters stating the unit and the gate results.
- Never push to `main`. Never merge. Never rebase, force push or reset shared history.
  Never create or move tags. The human is the sole merger.
- Scratch experiments are never committed. Discard them with `git restore`.
- If `gh` is unavailable push the branch anyway and put the PR title and description
  in the report for the human to open.

## ACCEPTANCE

Every item must be true.

[ ] STATE. `docs/work/STATE-2026-12.md` exists. Every line cites evidence as the exact
    command with its output tail or as a file path with line number. It covers `main`
    HEAD and tags, every branch and PR with its state, whether `chore/agent-harness`
    and `feat/credential-vault` exist and whether they merged, the Flyway migrations
    present, the CI jobs, the main ruleset if `gh api` can read it, merge commits on
    `main` as evidence of whether linear history is enforced, JDK and Docker versions
    and `gh auth status`.

[ ] DRIFT. The state report carries a table of every pinned dependency and plugin
    with its current version and latest release, gathered read-only with the
    versions-maven-plugin display goals. Nothing is changed. Upgrades worth doing are
    listed in one stub `docs/work/UNIT-6-dependency-refresh.md`.

[ ] RECOVERY. If `CLAUDE.md`, `scripts/verify-local.ps1` or the credential vault spec
    are missing from `main` restore them onto this branch from the newest copy found
    and name the source in the report.

[ ] CONTEXT. `CLAUDE.md` states the standing git rule above and keeps every Spring
    Boot 4 law, Jackson 3 law, port, environment fact and Windows note already in it.
    It gains these laws.
    - PowerShell 5.1 `Invoke-WebRequest` returns actuator vnd+json bodies as byte
      arrays. Poll HTTP with `curl.exe`. Join external command output with `-join`
      before any `-match`.
    - Evidence over assertion. Every status or architecture claim in a report cites a
      command output or a file and line.
    - Every law names the gate that enforces it or states that it is prose only.
    - Parallel worktrees smoke on their own `-AppPort`.
    `CLAUDE.md` stays under 250 lines.

[ ] TEMPLATE. `docs/work/TEMPLATE.md` holds the unit template with sections Goal,
    Acceptance, Constraints, Verification and Out of scope. Its rules state these.
    - One unit fits one agent session-day. Larger work is split.
    - The agent works closed loop and opens the PR itself.
    - The PR description states the unit and the gate results.
    - Every unit that introduces a new behavior class also adds its gate.

[ ] BACKLOG. `docs/specs/credential-vault.md` becomes
    `docs/work/UNIT-1-credential-vault.md` on the template. Its acceptance criteria are
    preserved in full and its git instructions follow the standing rule. `docs/specs`
    is removed. Stubs holding Goal and Acceptance only exist for the rest of Daraja
    core.
    - UNIT-2 token manager. OAuth client credentials, cache near 55 minutes,
      single-flight refresh, clock skew guard. Depends on UNIT-1.
    - UNIT-3 signers. STK password as base64 of shortcode plus passkey plus timestamp.
      SecurityCredential as RSA PKCS#1 v1.5 against the per-environment Safaricom
      certificate. Independent of UNIT-1.
    - UNIT-4 Daraja HTTP client. Timeouts, Resilience4j retry on idempotent calls only,
      circuit breaker, typed Daraja error mapping. Depends on UNIT-2.
    - UNIT-5 Daraja HTTP log. Mongo bound through `spring.mongodb.uri`, redacted
      request and response snapshots in `daraja_http_log`, `MongoTestContainer`
      activated. Depends on UNIT-4.

[ ] GATES. Executable gates exist for the laws below. ArchUnit is pinned explicitly in
    the parent `dependencyManagement` at the newest release that reads Java 25 class
    files and runs in `app` test scope. Grep gates live in `scripts/verify-gates.ps1`
    and run under Windows PowerShell 5.1 and pwsh 7. They read the file list from
    `git ls-files --cached --others --exclude-standard` so new files are gated before
    their first commit.
    - G1 ArchUnit. No production class in common, daraja or app depends on
      `com.fasterxml.jackson.databind` or `com.fasterxml.jackson.core`.
    - G2 grep. No `import tools.jackson.databind.ObjectMapper` and no
      `new ObjectMapper(` in any `src/main/java` file.
    - G3 ArchUnit over test classes. No class depends on a type named
      `TestRestTemplate`.
    - G4 ArchUnit. Only classes in `com.conduit360.app.audit` depend on
      `AuditLogRepository` or `AuditLogEntity`.
    - G5 ArchUnit. `com.conduit360.common` depends on nothing from
      `org.springframework`, `com.conduit360.daraja` or `com.conduit360.app`.
    - G6 ArchUnit. `com.conduit360.daraja` depends on nothing from
      `com.conduit360.app`.
    - G7 grep. No pom declares `<artifactId>spring-boot-starter-web</artifactId>`,
      `<artifactId>spring-boot-starter-test</artifactId>` or
      `<artifactId>flyway-core</artifactId>`.
    - G8 grep. Every tracked `.java .xml .yml .yaml .sql .md .ps1 .sh .properties`
      file is strict ASCII.
    - G9 grep. `README.md` contains no phase, roadmap or not implemented wording.
    - G10 grep. Flyway versions run 1 to N with no gap and no duplicate.

[ ] FINDINGS. A gate that finds a real violation in current code is never weakened.
    An ArchUnit test gets `@Disabled` naming the follow-up unit. A grep gate allowlists
    that exact file and line with a comment naming the follow-up unit. Follow-up units
    take the next free number in `docs/work`. Every finding is listed in the report
    with file and line.

[ ] GUARD. `.claude/settings.json` holds permission deny rules that refuse the agent
    `git merge`, `git rebase`, `git reset --hard`, `git push --force`, `git push -f`,
    `git push origin main`, `git push --tags`, `git tag -a`, `git tag -d` and
    `gh pr merge`. Read-only commands such as `git tag -n1` stay allowed. Use the rule
    syntax of the installed Claude Code version for every shell tool it exposes.

[ ] NEGATIVE CONTROL. Prove the gates bite. With uncommitted scratch edits made one at
    a time, show G2 failing on an added `import tools.jackson.databind.ObjectMapper`,
    G4 failing on an `AuditLogRepository` injected into a class outside the audit
    package and G8 failing on a non-ASCII character in a Java comment. Capture each
    failure output for the report. Discard every scratch edit with `git restore`. If
    Jackson 2 databind is absent from the classpath record that as the evidence for G1.
    Then run `gh pr merge --help` and capture the GUARD refusal. A command that runs
    instead of being refused means GUARD is not done.

[ ] LOOP. `scripts/verify-local.ps1` runs `scripts/verify-gates.ps1` before the Maven
    build. It accepts `-AppPort` defaulting to 8091, boots the app with
    `-Dspring-boot.run.arguments=--server.port=<port>`, sends every smoke request to
    that port and sweeps orphans on that port only. Parallel worktrees then smoke on
    offset ports without killing each other.
    `-SkipSmoke` and `-SmokeOnly` keep working.

[ ] CI. The `verify` job in `.github/workflows/ci.yml` runs
    `pwsh -File scripts/verify-gates.ps1` before the Maven build. Job names `verify`,
    `gitleaks` and `migration-guard` stay exactly as they are because `main` requires
    them by name.

[ ] SKILLS. `.claude/skills` holds three skills. Each is a folder with a `SKILL.md`
    carrying name and description frontmatter, when to use, steps, files touched, the
    gates that apply and one concrete example from this codebase.
    - add-migration. Next sequential Flyway version, append only, ddl-auto validate,
      an IT proving the schema.
    - add-audited-write. AuditService called in the same transaction, an IT asserting
      the `audit_log` row.
    - add-integration-test. Extend `AbstractPostgresIT`, MockMvc for web assertions,
      no `TestRestTemplate`, drive services directly instead of relying on
      `ApplicationReadyEvent`.

[ ] GREEN. `powershell -File scripts\verify-local.ps1` exits 0 and prints
    `VERIFY-LOCAL: GREEN` as its final line. The working tree is clean. The branch is
    pushed and the PR is open.

## CONSTRAINTS

- No production behavior change. Context, gates, scripts, CI and docs only.
- No dependency upgrade except the new pinned ArchUnit test dependency. Drift is
  reported, never applied.
- Pin and verify. The negative control is the proof that ArchUnit really runs on
  Java 25.
- Strict ASCII. No secrets. `README.md` stays limited to what the system is and how
  to run it.
- Command output copied into a tracked file is reduced to ASCII first. `gh` and
  Maven both print non-ASCII symbols.
- The host is Windows. Scripts run under Windows PowerShell 5.1 and pwsh 7.

## OUT OF SCOPE

Any vault code, any Daraja code, dependency upgrades, the Mockito dynamic agent
warnings, business features and ruleset changes on GitHub.

## CLOSED LOOP

Implement. Run `.\mvnw.cmd clean verify` and read the result from the bottom. The only
pass signal is every module SUCCESS plus the final BUILD SUCCESS line. Fix and repeat.
Then run `powershell -File scripts\verify-local.ps1` and repeat until it is green.
Never report done with a red gate.

## FINAL REPORT

1. State summary pointing to `docs/work/STATE-2026-12.md`
2. Tree of files created and changed
3. Gates added, each mapped to the law it enforces
4. Negative control evidence with the three gate failures and the GUARD refusal
5. Real violations found with file, line and the proposed follow-up unit
6. Drift summary confirming nothing was changed
7. The final 15 lines of `verify-local.ps1` output
8. Commits with hashes and the PR URL
9. Human actions needed before UNIT-1 and UNIT-2

Stop after the report. Do not start UNIT-1.
