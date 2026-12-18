# SignEasy Africa — verification implementation notes

## Implemented in this branch

- Android PDF import through the system document picker.
- Direct HTTP(S) PDF download with a 30 MB limit and PDF-content-type/extension checks.
- Visible signature placement, size adjustment, and PDF export using PDFBox.
- Save signed PDF through Android's document-creation picker.
- Share signed PDF through Android's share sheet.
- SHA-256 fingerprint calculation for a selected PDF.
- Fingerprint comparison against a separately obtained trusted reference hash.
- Unit tests for known SHA-256 output, case/whitespace normalization, and mismatch/malformed input.

## What document fingerprint verification means

A matching SHA-256 fingerprint means the selected file is byte-for-byte identical to the file represented by the trusted reference fingerprint. The reference hash must be obtained through a trusted channel and protected from substitution.

A fingerprint alone does **not** prove:
- who created or signed the PDF;
- the signer's identity;
- that the signer intended to sign;
- that a signature is legally valid;
- that the reference fingerprint itself is authentic.

This implementation is an integrity comparison, not a cryptographic PDF signature validator. A production validator should additionally validate embedded CMS/PAdES signatures, certificate chains, revocation status, timestamps, and trust policy.

## Identity verification — intentionally not represented as complete

The Android UI explicitly states that identity verification is not active. No ID number, identity document image, selfie, or biometric data is collected or uploaded by this feature branch.

A real identity verification feature requires:
1. Selecting an approved identity-verification/KYC provider for the intended markets.
2. A server-side integration; provider secrets must never be embedded in the APK.
3. A backend session endpoint that creates short-lived verification sessions.
4. Provider-hosted or provider-SDK capture and liveness checks where legally appropriate.
5. Signed webhook verification and server-side status reconciliation.
6. Minimal retention, access controls, encryption, deletion processes, and a POPIA impact/privacy review.
7. Clear consent, purpose limitation, user support, and an appeal/manual-review process.

Until a provider, backend endpoint, and credentials are configured and independently tested, the app must not display an identity as verified or imply that SignEasy has validated a person's identity.

## Release validation checklist

- [ ] Run `./gradlew testDebugUnitTest`.
- [ ] Run `./gradlew assembleDebug`.
- [ ] Test importing a local multi-page PDF on a physical Android device.
- [ ] Test direct HTTPS PDF download, invalid URL, non-PDF response, and file over 30 MB.
- [ ] Place signatures on multiple pages and verify their position in a PDF reader.
- [ ] Save the resulting PDF to Downloads and reopen it.
- [ ] Share the PDF to another app and confirm the recipient can open it.
- [ ] Calculate a fingerprint twice for the same file and confirm it matches.
- [ ] Modify a copy of the PDF and confirm the fingerprint comparison fails.
- [ ] Test with password-protected, malformed, very large, and unusual-size PDFs.
- [ ] Complete identity-provider integration and POPIA/security review before advertising identity verification.

## Known product limitation

The app's handwritten signature is an image embedded into the PDF. It is not yet a certificate-backed cryptographic electronic signature. The identity-verification UI is a transparent disabled-state notice, not a KYC implementation.
