# UNIT-2 Daraja token manager

Stub. Expand on docs/work/TEMPLATE.md before starting. Depends on: UNIT-1 merged.

## Goal

Obtain and cache Daraja OAuth access tokens so every Daraja call carries a valid bearer
token without hammering the OAuth endpoint. Client credentials come from the credential
vault (UNIT-1), never from config files.

## Acceptance

[ ] A1. OAuth client credentials grant against the Daraja token endpoint, with the
    consumer key and secret read from CredentialVault.
[ ] A2. Tokens are cached for about 55 minutes (Daraja issues 3599 s tokens) and reused
    until then.
[ ] A3. Single-flight refresh: N concurrent callers on an expired cache trigger exactly
    one token request; a test proves it.
[ ] A4. Clock skew guard: a token is refreshed early when within the skew margin of
    expiry; a test with a controllable Clock proves it.
[ ] A5. Tokens and credentials never appear in logs or toString output; a test proves it.
[ ] A6. WireMock or an in-test stub serves the token endpoint; no real Safaricom call.
[ ] GATE. A gate for the new behavior class, per TEMPLATE.
[ ] GREEN. verify-local.ps1 prints VERIFY-LOCAL: GREEN; branch pushed; PR open.
