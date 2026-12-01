# UNIT SPEC: credential-vault

Governing context: CLAUDE.md (repo root). This spec is one whole unit of work for one
agent session. Branch (human-cut): feat/credential-vault.

## OBJECTIVE

The platform's first secret store: envelope-encrypted credentials at rest, retrievable
by name, with a file-backed local implementation and a Postgres-backed implementation,
selected by profile. No Daraja calls yet - this unit is pure vault.

## WHY IT EXISTS

Phase 2 introduces real Safaricom secrets (consumer key/secret, passkey, initiator
credential, certificates). Those must never exist in plaintext at rest or in logs. The
vault is hardened now, while there is nothing to leak.

## IN SCOPE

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

## OUT OF SCOPE (do not touch)

Token manager, OAuth, signers, Daraja HTTP client, Mongo, WireMock stubs, any endpoint
exposing vault contents, key rotation tooling (rotated_at column may exist unused).

## ACCEPTANCE CRITERIA (each must be mechanically demonstrated)

A1. Unit tests (daraja): AES-GCM round trip; decryption with a different master key
throws; ciphertext tampering (flip one byte) throws; two encryptions of the same
plaintext produce different ciphertext and IVs.
A2. IT (app, extends AbstractPostgresIT): store then retrieve returns the original
bytes via JdbcCredentialVault against the Testcontainers Postgres; exists/delete
behave; audit_log contains credential.stored and credential.deleted rows for the
test entries.
A3. Migration guard clean: new migration is append-only next-sequential.
A4. No plaintext leakage: a test asserts that the JPA entity toString and the vault
service log output do not contain the secret bytes (store a recognizable marker,
assert absence in captured output).
A5. Full loop green: powershell -File scripts\verify-local.ps1 exits 0 (all prior 11
tests still pass plus the new ones).
A6. Strict ASCII across all new files; no TODOs; no secrets or real keys committed.

## EXPECTED NEW FILES (indicative, not a straitjacket)

daraja/src/main/java/com/conduit360/daraja/vault/CredentialVault.java
daraja/src/main/java/com/conduit360/daraja/vault/EnvelopeCrypto.java
daraja/src/test/java/com/conduit360/daraja/vault/EnvelopeCryptoTest.java
app/src/main/java/com/conduit360/app/vault/{entity,repository,JdbcCredentialVault,FileCredentialVault,config}
app/src/main/resources/db/migration/V2__platform_credentials.sql
app/src/test/java/com/conduit360/app/vault/CredentialVaultIT.java
.gitignore (append .vault/)

## PROPOSED-COMMIT SHAPE (adjust file lists to reality)

- feat(daraja): add credential vault api and aes-gcm envelope crypto
- feat(app): add platform credentials migration and jdbc vault
- feat(app): add file-backed local vault with dev master key
- test(app): add credential vault integration coverage

## SESSION END

Report per CLAUDE.md: summary, deviations, verification evidence (include the
VERIFY-LOCAL: GREEN line), proposed commit list. Stop at this spec's boundary.
