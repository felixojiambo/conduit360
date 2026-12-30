---
name: add-migration
description: Add a Flyway migration to conduit360 - next sequential version, append only, JPA mapping validated by ddl-auto validate, and an integration test proving the schema.
---

# add-migration

## When to use

Any change to the Postgres schema: a new table, column, index or constraint. Never use
it to edit an existing migration - merged migrations are immutable forever.

## Steps

1. List `app/src/main/resources/db/migration/`. The new version is the highest existing
   `V<n>` plus one. No gaps, no duplicates, no dotted versions.
2. Create `V<n+1>__<snake_case_description>.sql`. Strict ASCII. Lowercase SQL. Use
   `uuid primary key default gen_random_uuid()` and `timestamptz` as in `V1__baseline.sql`.
3. If a JPA entity maps the table, write or update it so `ddl-auto: validate` accepts
   it. jsonb columns map as `String` with `@JdbcTypeCode(SqlTypes.JSON)`.
4. Add or extend an IT that extends `AbstractPostgresIT` and asserts the schema through
   `information_schema` and a round trip through the repository or `JdbcTemplate`.
5. To fix a mistake in a merged migration, add a new version that corrects it.
6. Run `.\mvnw.cmd clean verify`, then `powershell -File scripts\verify-local.ps1`.

## Files touched

- `app/src/main/resources/db/migration/V<n+1>__<description>.sql` (new)
- the mapping entity under `app/src/main/java/com/conduit360/app/<feature>/` (if any)
- `app/src/test/java/com/conduit360/app/<feature>/<Feature>IT.java`

## Gates that apply

- G10 `scripts/verify-gates.ps1`: versions run 1..N, no gap, no duplicate.
- `ci/migration-guard.sh` (CI job `migration-guard`): merged migrations are never
  modified, deleted or renamed.
- `ddl-auto: validate` (`app/src/main/resources/application.yml:12`): every IT boot fails
  if the entity and the schema disagree.
- G8: strict ASCII.

## Example from this codebase

`app/src/main/resources/db/migration/V1__baseline.sql` creates `audit_log` and
`shedlock`. `AuditLogEntity` maps `audit_log` (details as jsonb via `@JdbcTypeCode`), and
`BootstrapIT.flywayAppliedBaselineMigration` proves the schema:

```java
Integer tables = jdbcTemplate.queryForObject(
    "select count(*) from information_schema.tables"
        + " where table_name in ('audit_log', 'shedlock')",
    Integer.class);
assertThat(tables).isEqualTo(2);
```

The next migration is `V2__<description>.sql` (UNIT-1 plans `V2__platform_credentials.sql`).
