# SignEasy Africa — independent security assessment plan

**Status:** Scope prepared; no independent penetration test has been performed. A clean CI run is not a penetration-test certificate.

## Systems in scope

1. Android app (APK), PDF import/rendering, signature placement, local cache and share intents.
2. Backend APIs and admin dashboard once deployed.
3. Identity-provider session creation and webhook callback handling.
4. Certificate/signing service, HSM or trust-service-provider integration.
5. Database, object storage, logs, backups, CI/CD and release pipeline.
6. Institutional tenant isolation, staff roles and approval workflow when implemented.

## Minimum test coverage

- OWASP MASVS / MASTG mobile controls: storage, cryptography, authentication, network, platform interaction, resilience and privacy.
- OWASP ASVS/API Security: object-level authorization, tenant isolation, authentication, session expiry, rate limiting, input validation, SSRF, injection, replay, CORS and error handling.
- PDF parser abuse: malformed, oversized, encrypted, polyglot, embedded-file, JavaScript/action, incremental-update and signature-tampering cases in an isolated test environment.
- Identity workflow: forged callbacks, invalid HMAC, stale timestamp, replay, duplicate events, mismatched user/session, cancelled/failed/ambiguous result, provider outage and manual-review bypass.
- Signing workflow: wrong certificate, expired/revoked certificate, untrusted chain, missing/invalid timestamp, altered PDF byte ranges, signature replacement and unauthorized signing.
- Secrets: repository history, APK contents, build logs, crash logs, CI artifacts and runtime configuration.
- Privacy: excessive collection, access by another tenant, over-retention, deletion failure, exports, logs and cross-border data flows.
- Operational controls: backup restore, key rotation, administrator MFA, audit log integrity and incident response.

## Rules of engagement

- Engage an independent qualified security company under a written scope and confidentiality agreement.
- Use test accounts, synthetic identity documents and non-production certificates only.
- No destructive testing, real customer data, production denial-of-service or social engineering without explicit written authorization.
- Agree test windows, source IPs, escalation contacts, evidence handling and emergency stop process.
- Require a report with severity, reproducible evidence, affected versions, remediation and retest results.
- Do not publish a security claim until critical/high findings are fixed and independently retested.

## Exit criteria

- No unresolved critical or high-risk findings.
- Medium findings remediated or accepted by a named risk owner with expiry and compensating controls.
- Retest report confirms fixes.
- Evidence and residual risks approved by the product owner and responsible party.
