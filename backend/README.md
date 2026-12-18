# SignEasy Africa Institutional API

Node.js API for the SignEasy Africa Android client. It uses Neon Managed Better Auth for identity and Neon Postgres for tenant-scoped institutional data.

## Runtime configuration
- `DATABASE_URL`: pooled Neon connection string; server only.
- `NEON_AUTH_BASE_URL`: Neon Auth issuer/base URL.
- `NEON_AUTH_JWKS_URL`: public JWKS URL used to validate bearer tokens.
- `APP_ORIGIN`: optional exact browser origin; native Android requests have no Origin header.

Never put the database URL or server credentials in the Android APK or repository.

## Security model
Every application query runs in a transaction after `SET LOCAL ROLE signeasy_api` and binds the verified JWT subject to `app.user_id`. Postgres RLS then limits rows to active organisation memberships. API-level role checks enforce business permissions. All writes to audit events are performed in the same transaction as the action, with a per-organisation SHA-256 hash chain. The API role has no UPDATE or DELETE privilege on audit_events.

## Routes
- GET /health
- GET /v1/me
- GET, POST /v1/organisations
- GET, POST /v1/organisations/:id/members
- GET, POST /v1/organisations/:id/documents (metadata registration; secure PDF upload/storage endpoint is a separate next phase)
- GET, POST /v1/organisations/:id/approvals
- POST /v1/approvals/:id/decision
- GET /v1/organisations/:id/audit

All routes except /health require a valid Neon Auth bearer JWT. Member invitation currently requires the target user to have registered already. Role assignment, approval decisions and audit writes are server-validated.

## Not yet production complete
This service does not yet upload PDFs, run an identity-verification provider, create PAdES PDF signatures, issue certificates, or perform independent POPIA/security certification. Configure custom SMTP and email verification, add MFA through a suitable self-managed identity solution if required, apply rate limiting and request monitoring, test with real Android sign-in, and complete legal/security review before institutional production use.
