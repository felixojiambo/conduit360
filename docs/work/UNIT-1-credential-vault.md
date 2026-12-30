# UNIT-1 credential vault

Governing context: CLAUDE.md (repo root). Branch: `feat/credential-vault`, cut by the
agent from an up to date `main`. Depends on: UNIT-0 merged. Rules for every unit:
docs/work/TEMPLATE.md.

## Goal

The platform's first secret store: envelope-encrypted credentials at rest, retrievable
by name, with a file-backed local implementation and a Postgres-backed implementation,
selected by profile. No Daraja calls yet - this unit is pure vault.

Why it exists: Daraja core (UNIT-2 to UNIT-5) introduces real Safaricom secrets
(consumer key/secret, passkey, initiator credential, certificates). Those must never
exist in plaintext at rest or in logs. The vault is hardened now, while there is nothing
to leak.

### In scope

1. daraja module - vault API and crypto (framework-free where possible):
    - CredentialVault interface: store(name, secretBytes), retrieve(name) ->
      Optional<byte[]>, exists(name), delete(name). Names are lowercase dot-separated
      (example: daraja.consumer-key).
    - EnvelopeCrypto: AES-256-GCM. Per-secret random data key (DEK) encrypts the value;
      the DEK is wrapped by a master key supplied as base64 32 bytes via environment
      variable CONDUIT360_VAULT_MASTER_KEY. Random 12-byte IVs per encryption; GCM tag
      authenticates; wrong key or tampered ciphertext must throw, never return garbage.
    - Vault values are byte[] end to end. No String secrets in APIs (avoids interning).
    - toString/logging of any vault type never includes plaintext or key material.
2. app module - wiring and storage:
    - Flyway migration (next sequential version) creating platform_credentials:
      id uuid pk default gen_random_uuid(), name varchar(120) unique not null,
      ciphertext bytea not null, dek_wrapped bytea not null, iv bytea not null,
      created_at timestamptz not null default now(), updated_at timestamptz.
    - JdbcCredentialVault (JPA entity + repository + service) implementing
      CredentialVault via EnvelopeCrypto; active on sandbox and prod profiles.
    - FileCredentialVault for the local profile: encrypted entries under ./.vault/
      (one file per name, same envelope format). ./.vault/ added to .gitignore.
    - Every store and delete is audited via AuditService (action credential.stored /
      credential.deleted, entityType credential, entityId = name). Values never audited.
    - Missing CONDUIT360_VAULT_MASTER_KEY fails fast at startup with a clear message
      ONLY when a vault-backed profile requires it; local profile may generate and
      persist a dev master key under ./.vault/master.key (gitignored) on first use.
3. testing - unit + integration coverage per acceptance below.

### Expected new files (indicative, not a straitjacket)

    daraja/src/main/java/com/conduit360/daraja/vault/CredentialVault.java
    daraja/src/main/java/com/conduit360/daraja/vault/EnvelopeCrypto.java
    daraja/src/test/java/com/conduit360/daraja/vault/EnvelopeCryptoTest.java
    app/src/main/java/com/conduit360/app/vault/{entity,repository,JdbcCredentialVault,FileCredentialVault,config}
    app/src/main/resources/db/migration/V2__platform_credentials.sql
    app/src/test/java/com/conduit360/app/vault/CredentialVaultIT.java
    .gitignore (append .vault/)

## Acceptance

Each must be mechanically demonstrated. Preserved in full from the original spec.

[ ] A1. Unit tests (daraja): AES-GCM round trip; decryption with a different master key
    throws; ciphertext tampering (flip one byte) throws; two encryptions of the same
    plaintext produce different ciphertext and IVs.
[ ] A2. IT (app, extends AbstractPostgresIT): store then retrieve returns the original
    bytes via JdbcCredentialVault against the Testcontainers Postgres; exists/delete
    behave; audit_log contains credential.stored and credential.deleted rows for the
    test entries.
[ ] A3. Migration guard clean: new migration is append-only next-sequential.
[ ] A4. No plaintext leakage: a test asserts that the JPA entity toString and the vault
    service log output do not contain the secret bytes (store a recognizable marker,
    assert absence in captured output).
[ ] A5. Full loop green: powershell -File scripts\verify-local.ps1 exits 0 (all prior
    tests still pass plus the new ones; the prior suite was 11 when this spec was
    written and is 17 after UNIT-0).
[ ] A6. Strict ASCII across all new files; no TODOs; no secrets or real keys committed.
[ ] GATE. The new behavior class (secret handling) gets its gate: at minimum an ArchUnit
    rule or grep gate that keeps vault types out of log statements or keeps
    CredentialVault implementations inside their packages, chosen and justified in the
    PR. Required by the TEMPLATE rule that new behavior brings its gate.
[ ] GREEN. Working tree clean, branch pushed, PR open per the standing git rule.

## Constraints

- Strict ASCII. No secrets or real keys anywhere; tests generate throwaway keys.
- daraja stays framework-free where possible (G5 binds common; daraja must not depend on
  app, G6).
- Use the add-migration, add-audited-write and add-integration-test skills.
- No dependency upgrades (UNIT-6 owns those).

## Verification

- `powershell -File scripts\verify-gates.ps1`
- `.\mvnw.cmd clean verify` (every module SUCCESS plus BUILD SUCCESS)
- `powershell -File scripts\verify-local.ps1` final line `VERIFY-LOCAL: GREEN`
- Commit shape (adjust file lists to reality):
    - feat(daraja): add credential vault api and aes-gcm envelope crypto
    - feat(app): add platform credentials migration and jdbc vault
    - feat(app): add file-backed local vault with dev master key
    - test(app): add credential vault integration coverage
- Open the PR with `gh pr create`; description at most 200 characters naming UNIT-1
  and the gate results. Never merge.

## Out of scope

Token manager, OAuth, signers, Daraja HTTP client, Mongo, WireMock stubs, any endpoint
exposing vault contents, key rotation tooling (rotated_at column may exist unused).
