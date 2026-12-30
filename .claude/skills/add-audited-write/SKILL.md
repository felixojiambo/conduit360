---
name: add-audited-write
description: Add a material write to conduit360 that calls AuditService at the time of the action in the same transaction, with an integration test asserting the audit_log row.
---

# add-audited-write

## When to use

Any service method that creates, changes or deletes state that matters: credentials,
merchants, payments, settlements, configuration. If you are unsure whether a write is
material, it is.

## Steps

1. Inject `com.conduit360.common.audit.AuditService` (the interface). Never inject
   `AuditLogRepository` or touch `AuditLogEntity` outside `com.conduit360.app.audit`.
2. Annotate the service method `@Transactional`. `JpaAuditService.record` joins the
   caller's transaction, so the write and its audit row commit or roll back together.
3. Call `auditService.record(AuditEvent.of(actor, action, entityType, entityId, details))`
   inside that method, at the time of the action. Not in a listener, not afterwards, not
   in a try/catch that swallows failures.
4. `action` is a dot-separated verb phrase (`credential.stored`). `details` never carries
   secrets, plaintext values or key material.
5. Write an IT extending `AbstractPostgresIT` that drives the service directly and
   asserts the `audit_log` row through `JdbcTemplate`.
6. Run `.\mvnw.cmd clean verify`, then `powershell -File scripts\verify-local.ps1`.

## Files touched

- the service under `app/src/main/java/com/conduit360/app/<feature>/`
- `app/src/test/java/com/conduit360/app/<feature>/<Feature>IT.java`

## Gates that apply

- G4 `ArchitectureLawsTest.g4AuditPersistenceIsPrivateToAuditPackage`: only
  `com.conduit360.app.audit` may depend on `AuditLogRepository` or `AuditLogEntity`.
- Same-transaction and no-secrets-in-details are prose only; the IT is the proof.

## Example from this codebase

`BootstrapIT.auditServicePersistsToPostgres` drives `AuditService` and asserts the row:

```java
auditService.record(AuditEvent.of(
    "test", "audit.wire.check", "system", "bootstrap-it", Map.of("phase", "1")));

Integer rows = jdbcTemplate.queryForObject(
    "select count(*) from audit_log where action = 'audit.wire.check'", Integer.class);
assertThat(rows).isNotNull().isEqualTo(1);
```

UNIT-1 applies this to the vault: `credential.stored` and `credential.deleted`, entity
type `credential`, entity id the credential name, value never audited.
