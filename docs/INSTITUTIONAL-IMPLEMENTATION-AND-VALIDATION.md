# Institutional Edition — implementation and validation plan

## Scope and honest status
The Android app is currently a single-device PDF signing client. This change adds a testable Kotlin domain foundation for organisation-scoped roles, sequential approval decisions, hash-chained audit records and Android Keystore detached payload signatures. It does not make the app a production multi-tenant SaaS or a legally validated e-signature service.

## Implemented in this foundation
- Organisation membership model with active-state, tenant-boundary and role permission checks.
- Roles: Owner, Admin, Author, Signer, Approver, Auditor and Viewer.
- Sequential approval state machine; assigned approver is checked, duplicate approvers are rejected, submitter self-approval is blocked, rejection is terminal.
- SHA-256 hash-chain audit primitive with deterministic canonical record hashing and chain verification.
- Android Keystore EC P-256 / SHA256withECDSA detached payload signer, configured to require user authentication.

## Required before production
1. Server-side organisation accounts: trusted authentication, tenant-scoped database row policies, invitations, membership lifecycle, MFA, session revocation, rate limits and server-side authorization. Client checks are never a security boundary.
2. Approval service: persist workflow definitions and decisions transactionally on the server; enforce separation of duties and immutable document-version hashes; notifications; replay/race-condition protection.
3. Tamper-evident audit: append-only server storage, canonical event schema, hash-chain verification, signed checkpoints anchored outside the database, trusted timestamps, retention/export controls and alerting. An in-memory chain is not durable or tamper-proof.
4. Identity verification: select a contracted provider after procurement and legal review. Prefer hosted/tokenized verification; do not store ID images or biometrics in the app by default. Record provider reference, result, assurance level, timestamp and consent only.
5. Cryptographic PDF signing: detached Android Keystore signatures are not PDF signatures. Production PDF signing must implement PDF ByteRange/CMS and an appropriate PAdES profile, certificate issuance, revocation checking, trusted timestamping, long-term validation and secure server/HSM key custody as applicable. A qualified trust service may be required for the intended assurance level.
6. POPIA/security review: map responsible-party/operator roles; lawful basis and purpose limitation; notices/consent where appropriate; data minimisation; retention/deletion; data-subject request process; operator agreements; cross-border transfer assessment; breach response; DPIA/PIA; access reviews; encryption in transit/at rest; secrets management; secure backups; dependency/SAST/DAST testing; penetration testing and incident runbooks.

## Test coverage
Unit tests cover tenant-boundary authorization, role permissions, approval sequencing, submitter/approver separation, rejection finality and audit-chain verification. These are domain tests, not a security certification. CI must run testDebugUnitTest before a release APK is produced.

## Release gate
Do not market the product as POPIA-compliant, identity-verified, tamper-proof or certificate-based/PAdES-signed until independent legal and security reviews and end-to-end provider-backed validation are complete.
