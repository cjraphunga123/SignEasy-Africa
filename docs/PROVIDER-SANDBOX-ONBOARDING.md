# SignEasy Africa — provider sandbox onboarding checklist

**Project status:** Provider selection confirmed by product owner. Sandbox accounts and credentials have not yet been issued. No production KYC or certificate-backed signing is enabled.

## A. Smile ID — identity verification sandbox

### Account setup
1. Create/sign in to the Smile ID partner portal from the official Smile ID site.
2. In the portal, open **Developers → Security Settings → Sandbox** and create sandbox credentials.
3. Record the Partner ID and sandbox API key in the deployment secret manager only. Never add them to GitHub source, Android Gradle files, app resources or an APK.
4. Register the backend HTTPS callback URL with Smile ID. The callback must be publicly reachable over HTTPS.
5. Ask Smile ID to confirm the exact South African identity-verification product, Android SDK package/version, test document types, required callback IP allowlist, and sandbox test cases for the account.
6. Start with provider-approved synthetic test identities. Smile ID currently documents VOTER_ID as the sandbox option while account KYC/funding is pending; confirm which South African test journey is enabled for this Partner ID.
7. Run success, reject, pending/manual-review, duplicate callback, invalid signature, stale callback, provider timeout and replay scenarios.
8. Verify the final outcome only from the signed server callback/status API; do not trust a mobile SDK "accepted" response as a completed verification.

### Callback authentication requirements
Smile ID V3 documents:
- Header `Response-Signature`: Base64 HMAC-SHA256.
- Header `Response-Timestamp`: webhook timestamp.
- HMAC input: timestamp + Partner ID + literal `sid_request`, with API key as HMAC secret.
- Reject timestamps outside five minutes.
- Support duplicate deliveries idempotently.
- Check the current provider callback IP allowlist.

A tested helper is in `backend/src/smile-webhook-auth.js`. It is not yet wired to a deployed callback. A persistent database-backed receiver, idempotency, IP filtering, monitoring and audit logging are still required.

### Data protection
Use the provider's hosted/mobile capture journey where appropriate. Retain only the minimum status, provider job reference and timestamps. Do not persist ID images, selfies, face templates or full ID numbers by default.

## B. LAWtrust / Altron Security — AES and PAdES sandbox

### Provider onboarding
Contact LAWtrust using the published details:
- Email: governance@lawtrust.co.za
- Telephone: +27 (0)12 676 9240
- Address: 20 Woodlands Drive, Woodlands Office Park, Woodmead, Johannesburg, South Africa.
- Website: https://www.lawtrust.co.za
- Altron Security integrated signing: https://security.altron.com/solutions/cryptography/integrated-signing

Request a technical and commercial onboarding session for SignEasy Africa. Specifically request:
1. Sandbox/test tenant and non-production client credentials.
2. Current API specification and supported authentication flow.
3. Confirmation whether integration should use CSC Cloud Signature Consortium, ADSS API, SigningHub API or another approved interface.
4. PAdES baseline/long-term validation profiles supported (for example PAdES-B-T / PAdES-B-LT / PAdES-B-LTA, if offered).
5. Certificate issuance and identity-proofing requirements, including how Smile ID outcomes can be used (if at all) in LAWtrust's registration authority process.
6. User consent/transaction confirmation and strong signer authentication requirements.
7. Timestamp authority, certificate-chain, OCSP/CRL, revocation and long-term validation arrangements.
8. Sandbox test certificates, test signer accounts, sample signed PDFs and validation tools.
9. Data-processing/operator agreement, hosting and data residency, retention, incident notification and POPIA responsibilities.
10. Production accreditation/service scope, pricing, SLA, support and exit/deletion procedures.

### Integration boundary
Do not implement guessed LAWtrust API endpoints. The public Altron material describes integrated signing via API, ADSS and CSC options, but the exact customer API contract and sandbox access must be supplied by LAWtrust. Keep signing private keys under provider-approved secure-signature-creation-device/HSM custody. The app must never generate or export a signer's private key.

## C. Integration acceptance gates

- [ ] Smile ID sandbox Partner ID and API key issued.
- [ ] Smile ID callback URL registered and reachable over HTTPS.
- [ ] Exact South African sandbox product and test IDs confirmed.
- [ ] Signed webhook test passes, including stale/replay/duplicate cases.
- [ ] Backend persistence and tenant authorization implemented and tested.
- [ ] LAWtrust sandbox tenant and technical API specification received.
- [ ] CSC/ADSS/PAdES profile and certificate policy agreed.
- [ ] Provider sandbox signing round-trip and independent PDF validation pass.
- [ ] POPIA roles, operator terms, retention, transfer and privacy notice approved.
- [ ] Independent security test and Samsung acceptance complete.

## D. What the product owner must supply

Only through the provider portals or an approved secure secret manager:
- Smile ID sandbox Partner ID and API key.
- Confirmation of the callback hostname/domain to register.
- LAWtrust/Altron sandbox tenant credentials and the official API specification after provider onboarding.

Do not paste secrets, real ID numbers, ID images, selfie images, private keys or keystore passwords into GitHub issues or chat.
