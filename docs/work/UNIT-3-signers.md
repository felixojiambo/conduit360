# UNIT-3 Daraja signers

Stub. Expand on docs/work/TEMPLATE.md before starting. Independent of UNIT-1.

## Goal

Pure, framework-free signing primitives in the daraja module for the two Daraja request
signatures: the STK push password and the SecurityCredential used by B2C, B2B, reversal
and balance calls.

## Acceptance

[ ] A1. STK password is base64(shortcode + passkey + timestamp) with timestamp formatted
    yyyyMMddHHmmss in Africa/Nairobi; a test pins a known input to a known output.
[ ] A2. SecurityCredential is the initiator password encrypted with RSA PKCS#1 v1.5
    against the per-environment Safaricom certificate (sandbox and production), then
    base64 encoded; a test encrypts with a throwaway test certificate and decrypts with
    its private key to prove the scheme.
[ ] A3. The certificate is selected per environment and never hard-coded in Java source.
[ ] A4. Signers take and return byte[] or char[] for secrets; no secret appears in logs
    or toString output.
[ ] A5. daraja stays free of app dependencies (G6).
[ ] GATE. A gate for the new behavior class, per TEMPLATE.
[ ] GREEN. verify-local.ps1 prints VERIFY-LOCAL: GREEN; branch pushed; PR open.
