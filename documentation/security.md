# Security review (OWASP Top 10, 2021)

Reviewed at the end of the build (Phase 9). Each item lists what protects the system, where it lives, and which
test proves it. Re-check this list whenever a module adds an endpoint, an upload or an outside integration.

| # | Risk | Protection | Where / proof |
|---|---|---|---|
| A01 | Broken access control | Every endpoint has `@PreAuthorize` with a **permission code** (never a role name). Record-level rules: parents only their linked children and students only themselves (`StudentOwnershipCheck`, `@PortalAccess`); teachers only their own class subjects. Multi-tenancy: the Hibernate tenant filter is enabled on every session and fails closed; JDBC queries filter `school_id` explicitly. A school can never reach another school's rows; only a Super Administrator may switch school (`X-School-Id`). | `SecurityIntegrationTest`, `TenantIsolationIntegrationTest`, `SchoolIsolationApiIntegrationTest`, `StudentIsolationIntegrationTest`, `PortalIntegrationTest`, `DashboardIntegrationTest` |
| A02 | Cryptographic failures | HTTPS only (HSTS one year, TLS 1.2/1.3, Mozilla intermediate ciphers). Passwords hashed with bcrypt (delegating encoder). Refresh tokens stored as hashes and rotated on use (reuse revokes all sessions). JWT HS256 with a secret of at least 32 characters. Database, Redis and MinIO are reachable only inside the Docker network. | `infrastructure/nginx/prod/site.conf.template`, `AuthenticationIntegrationTest`, `ProductionReadinessCheck` |
| A03 | Injection | JPA/JPQL with bound parameters everywhere; the few JDBC queries concatenate only constant SQL fragments and bind every value; sort fields are whitelisted (`PageRequests`). React escapes output; no `dangerouslySetInnerHTML`; Thymeleaf PDFs use `th:text` (escaped) only. CSV exports neutralise leading `= + - @` (spreadsheet formula injection). | code review; `PageRequests` |
| A04 | Insecure design | Money-moving and number-issuing operations take a row lock (`SELECT … FOR UPDATE`) and are idempotent. Payment reversal, payroll, expenses and result publication need a second person (approval workflows). Balances are derived, never stored. | `ExaminationNumberWorkflowIntegrationTest` (concurrency), `FinanceIntegrationTest`, `PayrollIntegrationTest` |
| A05 | Security misconfiguration | The `prod` profile refuses to start with development settings: fake payment gateway, development or short secrets, wildcard / non-HTTPS CORS, logged sign-in codes, weak database password, Redis without a password. Swagger is off by default; health details are hidden; `/actuator/*` other than health is closed at nginx; Prometheus needs its own credentials. Security headers: CSP (no inline scripts, no third-party origins), `X-Frame-Options DENY`, `nosniff`, `Referrer-Policy`, `Permissions-Policy`. | `ProductionReadinessCheck(+Test)`, `MetricsSecurityConfig`, `EdgeProtectionIntegrationTest` |
| A06 | Vulnerable components | Current Spring Boot 4 / Java 21 / React 19 releases, pinned in `pom.xml` and `package-lock.json`; base images rebuilt on every push to `main`. Dependabot or `npm audit` / OWASP dependency-check can be added to CI. | `.github/workflows/ci.yml` |
| A07 | Identification and authentication failures | Account lock-out after 10 failed sign-ins per 15 min; parent OTP: 5-minute codes, 5 guesses, 3 codes per 15 min, 60 s cooldown; access tokens live 15 min; logout revokes the session; password policy (length, letters and digits). Request limits per account, per anonymous address and per webhook caller (Redis), plus nginx per-address limits on `/api/v1/auth/`. | `AuthenticationIntegrationTest`, `PasswordPolicyTest`, `EdgeProtectionIntegrationTest` |
| A08 | Software and data integrity failures | Payment callbacks are verified with an HMAC-SHA256 signature and are idempotent on (method, transaction id). Uploads are checked by content signature, not only by name (a renamed program is refused). Images are built and deployed only from CI on `main`; deployment needs the `production` environment. | `FinanceIntegrationTest` (bad signature), `FileSignaturesTest`, `StudentRecordsIntegrationTest` |
| A09 | Logging and monitoring failures | Audit trail of every sensitive change (old/new values) and of sign-ins, role changes and overrides; structured JSON logs (ECS) in production, rotated by Docker; nginx JSON access log; Prometheus metrics; sign-in codes and SMS text are never logged in production. | `AuditTrailIntegrationTest`, `application-prod.yml` |
| A10 | Server-side request forgery | The server calls only configured providers (payment aggregator, SMS gateway, MinIO); no user-supplied URL is ever fetched. | code review |

## Uploads
- Size: 10 MB per file (5 MB for photos), 20 MB per request (Spring multipart and nginx `client_max_body_size`).
- Type: an allow-list per use (photos: JPEG/PNG/WebP; documents: PDF/pictures/Office/text) **and** a content check
  (`FileSignatures`). Files are stored under random keys inside the school's folder, never under the user's name, and
  are served with `Content-Disposition: attachment` and `X-Content-Type-Options: nosniff`.

## Request limits
| Layer | Limit (defaults) |
|---|---|
| nginx `/api/v1/auth/` | 30 per minute per address, burst 20 |
| nginx `/api/` | 20 per second per address, burst 60; 50 connections per address |
| nginx webhooks | 10 per second per address, burst 50 |
| API, before the token check | 3000 per minute per address (`RATE_LIMIT_CLIENT_PER_MINUTE`) |
| API, signed-in user | 300 per minute per account (`RATE_LIMIT_USER_PER_MINUTE`) |
| API, anonymous | 120 per minute per address (`RATE_LIMIT_ANONYMOUS_PER_MINUTE`) |
| Identity | 10 failed sign-ins per 15 min per identifier; OTP limits above |

Limits per address are generous on purpose: mobile networks in Tanzania put many phones behind one public address.
A refused request answers `429` with `Retry-After` (problem+json).

## Secrets
All secrets come from environment variables (`.env` on the server, readable by the deploy user only:
`chmod 600 .env`). Rotate `JWT_SECRET` to sign everyone out; rotate `PAYMENT_WEBHOOK_SECRET` together with the
provider. Never commit `.env`.
