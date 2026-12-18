# SignEasy Africa — security and production release gates

## Current implementation boundary

- PDF import and signing are performed on the Android device.
- Direct PDF downloads must use HTTPS and are capped at 30 MB.
- Signed output is saved through Android's document picker or shared through a content URI.
- The visible handwritten signature is an image placed in the PDF.
- SHA-256 fingerprint comparison detects byte-level differences only when the reference hash is authentic and delivered through a trusted channel.
- No identity document, selfie, biometric, or ID number is sent to a SignEasy server by the current verification screen.
- The current project has no production KYC provider integration or backend identity-verification service.

## Safeguards added in this development branch

- Android cleartext traffic is disabled in the manifest and the network security configuration.
- PDF downloads use HTTPS connections, reject embedded URL credentials, manually validate redirects (HTTPS only, maximum five), require a successful HTTP response, enforce a 30 MB streaming limit, and check the PDF magic header.
- Local PDF import and fingerprint verification validate the PDF header and reject known files larger than 30 MB.
- FileProvider is restricted to the app's dedicated `cache/documents/` directory rather than the entire cache directory.
- Temporary download output is deleted if validation or transfer fails.
- Unit tests cover PDF header recognition and file-size policy.

These controls reduce risk but are not a full mobile security assessment. A PDF magic header does not guarantee that a PDF is safe to parse; parser vulnerabilities and malformed-file denial of service still require testing and dependency updates.

## Production identity verification gates

Do not collect identity documents or biometric information until all of these are completed:

1. Select a provider and confirm South African ID/passport coverage, supported countries, liveness, face matching, pricing, data residency, service levels, and sandbox access.
2. Execute the appropriate provider contract and data-processing terms. Define controller/operator responsibilities and subprocessors.
3. Use a backend to create short-lived verification sessions. Keep provider API secrets exclusively in server-side secret storage.
4. Verify provider webhook signatures against the raw request body; enforce timestamp tolerance, replay protection, idempotency, and event deduplication.
5. Treat provider callbacks as untrusted until verified. Persist only the minimum decision, provider reference, timestamps, and evidence required for a documented purpose.
6. Do not store ID images or selfies unless strictly necessary and specifically approved. If retained, encrypt them, tightly restrict access, set deletion deadlines, and audit every access.
7. Obtain clear user notice and consent where required; explain purpose, data categories, retention, sharing, automated decisions, and how to request access/correction/deletion.
8. Complete a POPIA privacy impact assessment, security risk assessment, incident-response plan, and legal review before production use.
9. Provide manual review and an appeal path for uncertain or failed checks. Never equate a provider's technical result with a universal legal conclusion.

## Production document-signature gates

A handwritten signature image is not a certificate-backed cryptographic signature. A production-grade signing service should:

- use an established PDF signature implementation supporting PAdES/CMS detached signatures;
- keep private signing keys in an HSM or qualified trust-service provider, not in the APK or ordinary app storage;
- validate certificate chains against an explicitly configured trust policy;
- check certificate validity, revocation (OCSP/CRL), trusted timestamps, and document modification after signing;
- preserve signature byte ranges and incremental PDF updates;
- record signer intent, consent, identity-check reference, document hash, signing time, and audit events;
- test tampered PDFs, expired/revoked certificates, untrusted issuers, invalid timestamps, and multiple signatures.

## Release checklist

- [ ] CI unit tests pass.
- [ ] CI debug APK build passes and artifact is downloadable.
- [ ] Test import and HTTPS download on a physical Samsung device.
- [ ] Test multiple signatures on the same page and on different pages.
- [ ] Verify output placement and readability in at least two independent PDF readers.
- [ ] Test save, reopen, share, and recipient access.
- [ ] Confirm same-file fingerprint matches and modified-file fingerprint fails.
- [ ] Test malformed, password-protected, oversized, and unusual page-size PDFs.
- [ ] Run Android static analysis and dependency vulnerability review.
- [ ] Complete manual security and POPIA review.
- [ ] Only after CI and physical-device acceptance, build with the existing release keystore and verify with apksigner.
- [ ] Keep the release key and all passwords out of source control, APK resources, logs, and support messages.

## Current release decision

The verification work remains a development change. Do not advertise SignEasy Africa as identity-verified, certificate-signed, or production-compliant until the corresponding provider, cryptographic trust, backend, legal, and test gates are demonstrably complete.
