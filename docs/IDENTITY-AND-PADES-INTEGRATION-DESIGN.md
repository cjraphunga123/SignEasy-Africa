# SignEasy Africa — identity and cryptographic signing integration design

**Status:** Architecture proposal only. No identity provider, certificate provider, production signing certificate or credentials have been connected.

## Recommended provider split

### Identity verification: Smile ID (proposed)

Smile ID advertises South African identity-document checks, Android SDKs and server-side APIs. Its webhook documentation says the final webhook is the source of truth and requires signature validation, timestamp handling and replay-safe processing. These features make it a practical candidate for the South African and wider African market.

Production implementation must:
1. Create a verification session from the backend only.
2. Bind the session to an authenticated account, tenant and one-time server-generated nonce.
3. Launch the provider's supported Android capture/hosted flow using a short-lived session token.
4. Verify the provider's final webhook on the backend using the current provider-specified signature procedure, timestamp tolerance, constant-time comparison and replay/idempotency controls.
5. Query provider status when required; do not treat the mobile SDK callback or job-submission response as a final verification.
6. Store the minimum result and provider reference, not raw images by default.
7. Support manual review, retry, cancellation, appeal and provider outage states.

Do not place Smile ID partner/API secrets in the Android APK.

### Certificate-backed signing: LAWtrust / Altron Security (proposed)

For South African advanced electronic signatures, use a provider whose current accreditation and specific service scope have been verified with the South African Accreditation Authority and counsel. LAWtrust / Altron Security publicly describes its South African advanced electronic signature service and integration options. Obtain written confirmation of API access, user certificate issuance, signing consent, key custody, timestamping, revocation, validation and commercial terms before implementation.

Do not generate a self-signed application certificate and describe it as an Advanced Electronic Signature.

## PDF cryptographic format

Use a server-side PAdES implementation for PDF signatures. The European Commission Digital Signature Services (DSS) project documents PAdES creation and validation, including PDFBox-based PAdES support. Before adoption, pin a supported release, review its LGPL 2.1 licensing obligations, test Android/server compatibility and have counsel review the trust policy. The signing private key must remain in the accredited provider's HSM/secure signing service or another approved hardware-backed custody boundary.

A visible signature image may be added for appearance, but it is not the cryptographic signature. The signed PDF must contain a detached CMS signature with a valid PDF ByteRange, certificate chain, timestamp evidence and revocation information appropriate to the selected profile.

## Backend API boundary

Proposed endpoints (all authenticated and tenant-authorized):
- POST /v1/identity/sessions — create a short-lived provider session for the current user.
- GET /v1/identity/sessions/{id} — return a minimal status, never raw identity images.
- POST /v1/webhooks/smile-id — verify provider webhook authenticity before persisting final outcome.
- POST /v1/signing/requests — create a signing request after authorization, intent confirmation and identity policy checks.
- POST /v1/signing/requests/{id}/complete — request signing through the accredited provider's supported API.
- GET /v1/signing/requests/{id}/document — retrieve a signed output only for authorized parties.
- GET /v1/documents/{id}/validation — validate signature chain, trust status, timestamp, revocation and document integrity.

The backend must enforce object-level authorization on every document and tenant identifier. The Android app must never submit an arbitrary certificate alias, private key or untrusted identity decision.

## Audit record minimum

For each signing transaction, record a server-generated event ID, tenant and actor IDs, authenticated session reference, document SHA-256 before signing, signer-intent confirmation, identity-verification reference and outcome, provider transaction ID, certificate serial/issuer, signing time, timestamp authority evidence, final document hash, validation result and event sequence. Protect audit records against alteration and restrict access.

## Provider onboarding requirements

- Sandbox account and credentials issued directly to the legal entity.
- Written data-processing agreement, subprocessor and hosting location disclosures.
- API/SDK documentation and supported versions.
- Test identity data and test certificate.
- Production pricing, support/SLA, rate limits and exit/deletion terms.
- Confirmation of current South African accreditation and the exact service/product scope for any AES claim.
