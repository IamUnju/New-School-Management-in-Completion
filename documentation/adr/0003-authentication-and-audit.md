# ADR 0003: Authentication, authorisation and the audit trail

- Status: accepted
- Date: 2026-11-29

## Authentication
- Access tokens: JWT (HS256), 15 minutes. Claims include the user id, school id, role names and **permission codes**.
- Refresh tokens: 256-bit random values; only their SHA-256 hash is stored (`identity.user_sessions`). Every refresh
  revokes the presented session and opens a new one (rotation). Presenting an already-revoked token is treated as
  theft: all of the user's sessions are revoked.
- Logout, deactivation, password reset and role changes revoke sessions. An access token stays valid until it expires
  (at most 15 minutes): the accepted cost of stateless tokens.
- Parents sign in with phone + 6-digit SMS code (Redis, hashed with a server pepper, 5 minutes, 5 guesses,
  3 codes per 15 minutes per phone). The request answers identically for unknown numbers.
- Repeated failed password sign-ins lock the identifier for 15 minutes (Redis counter).
- The first Super Administrator is created from `BOOTSTRAP_SUPERADMIN_*` when none exists.

## Authorisation
- Endpoints check permission codes (`@PreAuthorize("hasAuthority('...')")`), never role names; roles are editable
  data. Record-level rules plug in as `OwnershipCheck` beans (used from Phase 2).
- A Super Administrator is a user without a school whose roles grant `SYSTEM_ADMINISTRATION`; they receive every
  permission and may act in any school via `X-School-Id`.
- Escalation guard: platform permissions never enter school roles; users grant only permissions they hold
  (self-service portal permissions excepted); nobody edits their own roles.
- Identity is not tenant-filtered by Hibernate (sign-in precedes tenant resolution); its repositories always take the
  school id explicitly. Identity needs school names and status through the `IdentitySchoolDirectory` SPI, which core
  implements, so identity does not depend on core.

## Audit trail
- `@AuditedEntity` entities: a Hibernate post-insert/update/delete listener (audit module) captures changed values
  (password hashes and other `ignore`d properties excluded; collections skipped) and writes `audit.activity_logs` +
  `audit.record_changes` in a before-transaction-completion callback, after all batched statements reached the
  database and inside the same transaction. The audit rows commit or roll back with the change.
- Actions that are not plain entity changes (sign-in, failed sign-in, password reset, role assignments and role
  permission sets) are recorded explicitly through `AuditApi`; failed sign-ins use their own transaction so they
  survive the rejected request.
- Users are never deleted (audit rows reference them); they are deactivated.
