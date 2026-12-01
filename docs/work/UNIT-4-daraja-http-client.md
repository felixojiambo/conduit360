# UNIT-4 Daraja HTTP client

Stub. Expand on docs/work/TEMPLATE.md before starting. Depends on: UNIT-2 merged.

## Goal

One HTTP client for every Daraja call, with bounded latency, safe retries and typed
errors, so callers never handle raw HTTP or retry non-idempotent payment requests.

## Acceptance

[ ] A1. Connect and read timeouts are configured per environment and tested against a
    slow WireMock stub.
[ ] A2. Resilience4j retry applies to idempotent calls only (token fetch, status
    queries); payment-initiating calls are never retried; a test proves both.
[ ] A3. Resilience4j circuit breaker opens on repeated Daraja failures and fails fast;
    a test proves open and half-open behavior.
[ ] A4. Daraja error responses map to typed exceptions (errorCode, errorMessage,
    requestId); unknown shapes map to a generic typed error, never a raw string.
[ ] A5. Bearer tokens come from the UNIT-2 token manager.
[ ] A6. WireMock stubs only; no real Safaricom call in tests.
[ ] GATE. A gate for the new behavior class, per TEMPLATE.
[ ] GREEN. verify-local.ps1 prints VERIFY-LOCAL: GREEN; branch pushed; PR open.
