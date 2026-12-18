# SignEasy Africa provider bridge (sandbox foundation)

This directory is an isolated Node.js 20+ backend integration foundation. It is not yet a deployed backend and does not yet create identity sessions or execute provider signing.

## Current implementation

- Smile ID V3 webhook signature verification helper.
- Five-minute timestamp freshness check, constant-time digest comparison and support for overlapping active API keys during key rotation.
- Unit tests for valid, invalid, missing, stale and key-rotation cases.

## Run tests

```sh
npm test
npm run check
```

## Sandbox configuration

1. Copy `.env.example` to a local secret store or deployment environment; do not commit a populated file.
2. Obtain Smile ID sandbox Partner ID and API key from the Smile ID portal.
3. Configure a publicly reachable HTTPS callback URL and register it with Smile ID.
4. Implement persistent, idempotent webhook handling before enabling callbacks. Persist only a minimal allowlisted outcome and internal reference; never store raw webhook payloads, ID images or biometric material by default.
5. Complete the provider's callback IP allowlist and signature checks. The verifier in `src/smile-webhook-auth.js` implements the documented V3 HMAC procedure; it must be wired to the deployed callback and tested against provider sandbox deliveries before use.
6. Select and document the exact South African identity product and test document type with Smile ID. The provider currently documents VOTER_ID as the pre-KYC sandbox test option; production identity document types require account activation and funding.

## Signing provider

LAWtrust/Altron's public information confirms API-based integrated signing and CSC/ADSS integration options, but does not publish a public self-service sandbox API contract in the materials reviewed. Do not invent endpoint paths or issue certificates locally. Obtain provider-approved sandbox API specifications, client credentials, test certificates, signature profile (PAdES), timestamp/revocation policy and commercial/legal onboarding documents before implementing the adapter.

## Security boundary

- Provider credentials belong in a backend secret manager, never Android resources, BuildConfig, source control or APK assets.
- Android receives only short-lived user-scoped workflow tokens or hosted-flow URLs, never provider API keys or private signing keys.
- Do not process real identity documents in development. Use provider-approved synthetic sandbox identities.
- The current helper does not constitute a complete webhook receiver: persistence, idempotency, authorization, callback IP filtering, alerting and audit events remain required.
