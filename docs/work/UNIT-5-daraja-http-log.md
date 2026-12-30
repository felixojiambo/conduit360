# UNIT-5 Daraja HTTP log

Stub. Expand on docs/work/TEMPLATE.md before starting. Depends on: UNIT-4 merged.

## Goal

Every Daraja request and response is recorded in MongoDB for support and
reconciliation, with secrets redacted before anything is written.

## Acceptance

[ ] A1. Mongo is bound through spring.mongodb.uri (local profile on port 27018).
[ ] A2. Each Daraja exchange writes one document to daraja_http_log holding redacted
    request and response snapshots, status, latency and the correlating request id.
[ ] A3. Redaction removes bearer tokens, passwords, SecurityCredential and passkey
    values; a test stores a recognizable marker and asserts its absence in Mongo.
[ ] A4. MongoTestContainer in the testing module is activated (it is a placeholder
    today) as a singleton per JVM, mirroring PostgresTestContainer.
[ ] A5. An IT asserts the stored document against the Testcontainers Mongo.
[ ] GATE. A gate for the new behavior class, per TEMPLATE.
[ ] GREEN. verify-local.ps1 prints VERIFY-LOCAL: GREEN; branch pushed; PR open.
