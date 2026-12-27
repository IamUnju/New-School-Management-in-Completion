# School Management System

Multi-school management system for Tanzania, Baby Class to Form 6. It is a modular monolith:
Spring Boot 4 (Java 21) + PostgreSQL 16 + Redis + MinIO, with a React + TypeScript frontend.

- **Build guide:** `AI_BUILD_PROMPT.md` (Part A, the master context, is also `CLAUDE.md`)
- **Schema:** Flyway migrations in `backend/src/main/resources/db/migration` (reference copy in `database/`)
- **Architecture decisions:** `documentation/adr/`
- **API conventions and auth contract:** `documentation/api-notes.md`
- **Security review (OWASP Top 10):** `documentation/security.md`
- **Production runbook:** `infrastructure/environments/production/README.md`

## Build status

| Phase | Scope | Status |
|---|---|---|
| 0 | Skeleton, shared kernel, infrastructure, CI | ✅ done |
| 1 | Foundation: schools & academic structure, users/roles/permissions, JWT + OTP sign-in, audit trail | ✅ done |
| 2 | Students: admission, guardians, enrollment history, transfers, documents, medical, discipline, daily attendance, Excel/CSV import, year-end promotion | ✅ done |
| 3 | Academics (subjects, curriculum, combinations, class subjects, electives, teacher assignments, activity calendar), staff records (HR minimum), timetable with Timefold Solver (generation, edits, publish, absences, PDFs) | ✅ done |
| 4 | Finance (fee structures, invoices, payments with allocation, receipts, two-person reversals, mobile money gateway + signed webhook, statements, debtors), exam fee clearance and automatic exam numbers, SMS outbox (console / Beem / Africa's Talking) | ✅ done |
| 5 | Examinations & results: grading per education level (percentage / competency, points, divisions from best N), assessment types and weights, assignments with online submission, mark entry (DRAFT → SUBMIT, own subjects only, papers only for students with an exam number), examination subjects / papers / schedule, result computation with positions, per-class approval, publication with SMS, report card PDFs, broadsheet Excel | ✅ done |
| 6 | HR & payroll: contracts, qualifications, documents, staff attendance, leave types and requests with approval and balances, staff self-service leave; salary components with effective-dated rates (PAYE table, NSSF, WCF, SDL, HESLB), structures and assignments, monthly runs (DRAFT → CALCULATED → APPROVED by another person → PAID), unpaid-leave deduction, payslip PDFs, bank CSV, statutory summaries, salary SMS, PayrollPaidEvent | ✅ done |
| 7 | Accounting (chart of accounts, periods, PostingService for fees / reversals / payroll / expenses / other income, manual journals and reversals, expense request → approval → record → payment, budgets, income statement / balance sheet / cash flow / trial balance / expenses / revenue / budget vs actual with PDF and Excel), generic approval workflow engine (results, reversals, payroll, expenses) with inbox and bell, events / announcements / holidays / calendar, all automatic SMS (fee reminders 7 and 1 days before and weekly when overdue, absence, events, exam schedule, announcements), bulk SMS and personal notification preferences | ✅ done |
| 8 | Portals & analytics: parent PWA (switch children; class, attendance, balance, pay now, exam number, published results with trends, report card PDFs, invoices and receipts, timetable, assignments, events, holidays, announcements; Kiswahili by default; offline copy of last-viewed data), student portal (timetable, assignments with hand-in, results), teacher home (today, marks pending, assignments to mark, my classes), school / accountant / HR dashboards cached in Redis | ✅ done |
| 9 | Hardening & deployment: OWASP review, upload content checks, request limits (Redis + nginx), production safety check, security headers / CSP, metrics credentials, performance indexes and N+1 guard, JSON logs, production compose with HTTPS (Let's Encrypt), verified backups with restore, CI deploy over SSH with automatic rollback | ✅ done |

## Architecture

```
            phones / browsers (PWA, Kiswahili first)                payment aggregator      SMS gateway
                          │ HTTPS                                    (callbacks, HMAC)      (Beem / AT)
                          ▼                                                 │                  ▲
                 ┌──────────────────┐  Let's Encrypt (certbot)               │                  │
                 │      nginx       │  TLS, CSP & security headers, limits   │                  │
                 └──┬────────────┬──┘                                        │                  │
            /       │            │  /api                                     │                  │
                    ▼            ▼                                           ▼                  │
             ┌──────────┐  ┌──────────────────────────────────────────────────────────────┐   │
             │ web      │  │ api — one Spring Boot modular monolith (Java 21)              │───┘
             │ (React   │  │  core · identity · students · academics · examinations ·      │
             │  SPA)    │  │  finance · hr · payroll · timetable · events · accounting ·   │
             └──────────┘  │  communications · audit · reporting                          │
                           │  shared: security (JWT, permissions, tenant filter), storage, │
                           │  numbering, rate limits, config                               │
                           └───────┬──────────────────┬───────────────────┬───────────────┘
                                   ▼                  ▼                   ▼
                       PostgreSQL 16 (one schema   Redis (OTP, limits,   MinIO (photos, documents,
                       per module, Flyway,         dashboard cache,      assignments)
                       event publication log)      ShedLock)
```

- **Modules** talk only through public `XxxApi` interfaces and events (verified by Spring Modulith on every build);
  each owns one PostgreSQL schema; `reporting` reads across schemas only through `reporting.v_*` views (ADR 0001).
- **Tenancy:** every school-owned row has `school_id`; the Hibernate filter is always on and fails closed (ADR 0002).
- **Security:** permission codes, record-level ownership (teachers, parents, students), audit trail (ADR 0003,
  `documentation/security.md`).
- **Deployment:** CI builds images, the Deploy workflow rolls them out to one server with backups and automatic
  rollback (ADR 0004).

## Automations

| What | When | Where |
|---|---|---|
| Term invoices for every active enrollment (idempotent) | daily 06:15 once the term has started | `finance` `TermInvoicingJob` |
| Payment posting, allocation (oldest invoice first), receipt | on mobile-money callback or manual entry | `finance` |
| Examination number issued when fees reach the clearance rule | on `PaymentConfirmedEvent`, rule change, registration opening | `examinations` `ExaminationEligibilityService` |
| Review flag on an examination number | on `PaymentReversedEvent` | `examinations` |
| Journal for every fee payment, reversal, payroll and expense | on the domain event | `accounting` `PostingService` |
| SMS: invoice issued, payment received, exam number, results published, absence, payroll paid, announcements | on the domain event | `communications` outbox |
| Fee reminders 7 and 1 days before the due date, then weekly while overdue | daily | `communications` `ReminderJobs` |
| Exam-schedule reminders to teachers, event reminders | daily | `communications` `ReminderJobs` |
| SMS outbox delivery with retries and backoff | every 15 s | `communications` dispatcher (ShedLock) |
| Retry of undelivered domain events | on restart | Spring Modulith event publication registry |
| Dashboards refreshed | cached 2 minutes per school | `reporting` |
| Database + files backup (verified, 14 days, off-site copy) | nightly 01:30 and before every deployment | `infrastructure/backup` |
| Certificate renewal | twice a day (renews when close to expiry); nginx reloads every 6 h | `certbot` container |
| Build, test, image push | every pull request / push to `main` | `.github/workflows/ci.yml` |
| Deployment with health check and rollback | after CI succeeds on `main` (approval optional) | `.github/workflows/deploy.yml` |

## Production

See `infrastructure/environments/production/README.md` for the full runbook. In short:

```bash
# on the server, in /opt/school-management, with .env filled in (DOMAIN, IMAGE_PREFIX, secrets)
infrastructure/deploy/init-letsencrypt.sh        # first HTTPS certificate
infrastructure/deploy/deploy.sh <commit-sha>     # backup → pull → start → health/smoke check → rollback on failure
infrastructure/backup/install-backup-cron.sh     # nightly backups
infrastructure/backup/restore-postgres.sh <file.dump> [files.tar.gz]
```

The API refuses to start in the `prod` profile with development settings (fake payment gateway, development
secrets, non-HTTPS CORS, logged sign-in codes, weak database password).

## Repository layout

```
backend/          Spring Boot API (14 modules + shared kernel under com.schoolmanagement)
frontend/         React app (Vite, Tailwind, shadcn/ui, TanStack Query, Zustand, i18n sw/en)
infrastructure/   docker/ (Dockerfiles), nginx/ (dev + prod/), backup/, deploy/, monitoring/, environments/
database/         reference schema and migration notes (not executed)
documentation/    ADRs, API notes, security review
scripts/          dev helpers (dev-up, reset-db, run-all-tests)
.github/workflows ci.yml (tests, lint, deployment-file checks, images on main), deploy.yml (production over SSH)
```

## Run everything with Docker

```bash
cp .env.example .env        # set JWT_SECRET (openssl rand -base64 48) and passwords
docker compose up -d --build --wait
```

Open http://localhost (nginx). In the `dev` profile the first start creates the Super Administrator
**superadmin / ChangeMe2026** (set `BOOTSTRAP_SUPERADMIN_PASSWORD` to choose your own; change it after signing in).
Register a school from **Shule → Sajili shule** (Schools → Register school), or run `./scripts/seed-demo-school.sh`.

Useful URLs:
- App: `http://localhost/`
- API ping: `http://localhost/api/v1/system/ping`
- Health: `http://localhost/actuator/health`
- Swagger UI: `http://localhost/swagger-ui/index.html`
- MinIO console: `http://localhost:9001`

If a port is already taken on your machine, set `HTTP_PORT`, `POSTGRES_HOST_PORT`, `REDIS_HOST_PORT`,
`MINIO_HOST_PORT` or `MINIO_CONSOLE_HOST_PORT` in `.env`.

## Local development

```bash
./scripts/dev-up.sh                         # postgres, redis, minio in Docker
cd backend && mvn spring-boot:run           # API on :8080, profile dev, local-disk storage
cd frontend && npm install && npm run dev   # web on :5173, proxies /api to :8080
```

The `dev` profile defaults to `localhost:5432` / `localhost:6379`. If you changed the host ports, pass
`DB_URL=jdbc:postgresql://localhost:<port>/school_management` and `REDIS_PORT=<port>`.

## Tests

```bash
./scripts/run-all-tests.sh      # same as CI
cd backend && mvn verify        # needs Docker (Testcontainers: postgres:16-alpine, redis:7-alpine)
```

Backend tests include (294 in total):
- `ModularityTests`: Spring Modulith boundary verification. It also writes module diagrams to `target/spring-modulith-docs`.
- `FlywayMigrationIntegrationTest`: all 25 migrations apply, the `reporting` schema exists and JPA validates.
- `TenantIsolationIntegrationTest`: one school cannot read or write another school's rows, including load by id.
- `NumberSequenceServiceIntegrationTest`: 400 concurrent numbers with no duplicates; a rollback does not consume a number.
- `SecurityIntegrationTest`: 401/403 as problem+json, permission-code authorization, school switching only for Super Administrator.
- Unit tests for UUIDv7, Money, phone normalisation, storage keys and adapters, JWT issue/verify.
- Phase 1: `SchoolOnboardingIntegrationTest` (whole structure, roles, admin, event, audit, suspension),
  `AcademicStructureApiIntegrationTest`, `SchoolIsolationApiIntegrationTest` (cross-school reads/writes are 404,
  school switching), `AuthenticationIntegrationTest` (lockout, refresh rotation + reuse detection, logout, parent OTP,
  rate limits, password reset), `UserAndRoleManagementIntegrationTest` (escalation rules), `AuditTrailIntegrationTest`
  (old/new values, no password hashes, sign-ins, role changes), plus unit tests for academic-year rules,
  Tanzanian defaults, class naming and the password policy.
- Phase 2 (`students/`): admission numbers, guardians shared by siblings and the one-primary-contact rule,
  transfers and capacity, leaving and re-admission, portal accounts (parent OTP sign-in), photo and document
  upload, medical/discipline permissions, attendance (StudentAbsentEvent published once per absence),
  promotion preview/confirm (repeaters, graduates, re-runs are safe), all-or-nothing import with a row report,
  school isolation for every endpoint, plus unit tests for promotion rules, class placement and the CSV/Excel reader.
- Phase 3: `TimetableConstraintsTest` (Timefold ConstraintVerifier, one test per hard/medium/soft rule),
  `TimetableSolverTest` (a real week solved with no clashes), `ClashDetectorTest`, `HrIntegrationTest`,
  `AcademicsIntegrationTest` (defaults on onboarding, curriculum → class subjects, electives, combinations,
  teacher assignments and load, activity calendar) and `TimetableIntegrationTest` (periods → background generation
  → clash-checked edits → PDF → publish → absence with a free replacement → teacher's own timetable).
- Phase 4:
  - Unit tests:
    - `InvoiceCalculatorTest`: who is charged what, discounts, scholarships, rounding.
    - `PaymentAllocatorTest`: oldest invoice first, credit.
    - `ControlNumbersTest`, `ExaminationNumberFormatTest`.
    - `ClearanceRuleTest`: grade rule before the general rule, arrears, status steps.
    - `OutboxRulesTest`: template rendering, retry backoff.
  - `FinanceIntegrationTest`:
    - idempotent term invoicing, boarders and optional fees, discounts
    - allocation and statement, duplicate references, receipt PDF, debtors with ageing
    - overpayment credit, two-person reversal with audit
    - signed webhook (recorded / duplicate / bad signature / unknown reference), mobile money
    - copying structures to a new year, school isolation
  - `ExaminationNumberWorkflowIntegrationTest`:
    - enrollment → invoice → payment → exam number → SMS queued and sent
    - override by the Head Teacher only, review after a reversal
    - 8 concurrent payments plus 5 concurrent checks of one student give unique, gap-free numbers
- Phase 5:
  - Unit tests:
    - `GradingSchemeTest`: band boundaries (74.99 / 75), divisions from the best 7 (O-Level) and best 3 (A-Level), fewer
      subjects than N, competency grades, invalid scales.
    - `ResultCalculatorTest`: marks out of any maximum, type weights per level, missing types, weights inside a type,
      competency averages, overall average and division.
    - `PositionsTest`: ties share a position.
    - `MarkRulesTest`: draft → submit, absent / exempt, assessment rules, report card approval and publication.
  - `ResultsWorkflowIntegrationTest`:
    - teacher marks only for own subjects; papers only for students with an examination number
    - computation with weights, grades and positions; reject → recompute → approve → publish
    - SMS, PDFs and Excel; results frozen after publication
    - online assignment submission; grading is editable data and isolated per school
- Phase 6:
  - Unit tests:
    - `PayrollCalculatorTest`: every PAYE bracket, gross, NSSF before tax, HESLB, loans, employer NSSF / WCF / SDL,
      unpaid-leave reduction, non-taxable earnings, net pay.
    - `ComponentRatesTest`: effective-dated rates, contiguous tax brackets, the run life cycle with a second approver.
    - `LeaveAndWorkingDaysTest`: working days, leave decisions and cancellation, contracts, attendance rules.
  - `HrRecordsIntegrationTest`: contracts, qualifications, documents, attendance register and summary, leave balance /
    overlap / approval rules (never one's own leave).
  - `PayrollIntegrationTest`:
    - salaries, raises and the employee's own items; unpaid leave
    - calculation, approval by another person, bank file, statutory totals, payslips
    - payment closes the month and sends SMS; results frozen; isolated per school
- Phase 7:
  - Unit tests:
    - `JournalEntryTest`: balanced journals post and freeze, unbalanced / one-sided ones are refused, only posted journals reverse.
    - `AccountingRulesTest`: payment methods → cash accounts, payroll components → liabilities, chart template integrity,
      monthly periods and closing, expenses follow their request, budgets editable only as drafts.
    - `FeeReminderScheduleTest` (7 days / 1 day before, weekly while overdue), `EventsDomainTest` (audiences, dates, announcement life cycle).
  - `AccountingIntegrationTest`: fee payments post journals and reversals post reversing journals; expenses need approval by
    another person and post when paid; manual journals, periods, budgets, every report and its PDF / Excel export.
  - `EventsAndCommunicationsIntegrationTest`: events reach their audience and the calendar; announcements and bulk SMS;
    fee reminders, absence SMS and opt-out preferences.
- Phase 8:
  - Unit tests: `DashboardFiguresTest` (term totals, collection rate, continuous day axis), `StudentOwnershipCheckTest`
    (parents reach linked children only, students themselves only).
  - `PortalIntegrationTest`: a parent sees only their own children on every portal endpoint (403 otherwise, also across
    schools); fees, receipt PDFs (another child's receipt is 404), pay now (parents only, validated amount); a student
    sees only themself; calendar and announcements follow the child's class / grade audience.
  - `DashboardIntegrationTest`: school / finance / HR figures, Redis caching per school, isolation between schools,
    fee and salary figures hidden from viewers without `FINANCE_VIEW` / `PAYROLL_VIEW`, 403 for teachers.
  - `ResultsWorkflowIntegrationTest` (extended): approved-but-unpublished results are invisible in the portal; after
    publication the card, its PDF and the trend point appear; another student's cards are 403.
- Phase 9:
  - Unit tests: `FileSignaturesTest` (content must match the type; renamed programs refused; the whole file is still
    stored), `ProductionReadinessCheckTest` (fake gateway, development secrets, non-HTTPS CORS, logged codes refused;
    weaker choices only warned).
  - `EdgeProtectionIntegrationTest`: limits per anonymous address, per account (not per address) and for payment
    callbacks, `429` with `Retry-After`; health probes never limited; Prometheus needs its own credentials.
  - `QueryCountIntegrationTest`: students, invoices, payments, debtors, statement, staff and attendance lists run the
    same SQL for 3 rows as for 9 (no N+1).
  - `StudentRecordsIntegrationTest` (extended): a program named `.pdf` is refused with `FILE_CONTENT`.

## Key technical decisions

- **IDs:** UUIDv7 generated in Java (`UuidV7`). Entities extend `BaseEntity` and map their table's key column
  with `@AttributeOverride(name = "id", column = @Column(name = "<table>_id"))`.
- **Tenancy:** school-owned entities extend `TenantOwnedEntity`. The Hibernate filter is auto-enabled and fails
  closed (see ADR 0002).
- **Security:** stateless JWT (HS256) through Spring Security's resource server. Authorities are permission
  codes, and record-level rules plug in as `OwnershipCheck` beans.
- **Events:** Spring Modulith JDBC event publication registry (`public.event_publication`, migration V17).
- **Numbers:** `NumberSequenceService` uses `core.number_sequences` (V16) with an atomic upsert and a row lock.
- **Storage:** `FileStoragePort` with local-disk (dev/test) and MinIO adapters (`STORAGE_PROVIDER`).
- **Jobs:** `@Scheduled` + ShedLock on Redis, and a bounded async executor that propagates tenant and security context.
- **Audit trail:** entities annotated `@AuditedEntity` are recorded automatically (old/new JSONB) by a Hibernate
  listener in the same transaction; sign-ins, password resets and role/permission changes are recorded explicitly
  through `AuditApi` (see ADR 0003).
- **Students:** admission numbers `{SCHOOL}/{YEAR}/{NNNN}` from `NumberSequenceService`; one enrollment row per
  student per year (transfers move the class of the active enrollment and are logged in `student_transfers`);
  promotion uses grade-level sequence numbers, never hardcoded grades; files are stored by key through `FileStoragePort`.
- **Timetable:** Timefold Solver 2.8 (hard: class/teacher/room clashes by time, room availability, teacher weekly
  maximum; medium: unplaced lessons; soft: one lesson of a subject per day, mathematics/sciences in the morning,
  balanced teacher days). Generation runs in the background with progress; the result is re-checked before it
  is saved as a draft, and manual edits use the same clash rules. PDFs: Thymeleaf + OpenHTMLtoPDF.
- **New schools** get default fee categories (Tuition, Examination, Boarding, Transport, Meals, Uniform; schools registered
  earlier use "Load default categories") and Tanzanian default subjects, the national curriculum per grade level and A-Level combinations
  from a `SchoolRegisteredEvent` listener (idempotent; also available as "Load Tanzanian defaults").
- **Sign-in:** JWT access token (15 min) + rotating refresh token stored hashed; parent phone + SMS code sent through
  the configured SMS provider (the console provider logs it in the dev profile).
- **Fees:**
  - Balances are never stored: they come from `finance.v_invoice_balances`, which now also carries `school_id`
    (migration V20). V20 also adds `school_id` to finance child rows and exam numbers, so the tenant filter covers them.
  - Every payment, allocation and invoice run takes the student's fee-account row lock.
  - Each student's account is created race-free (`INSERT … ON CONFLICT DO NOTHING`).
  - Money not yet used is kept as credit and pays the next invoice.
  - Receipt PDFs are rendered on request (Thymeleaf + OpenHTMLtoPDF, through the shared `HtmlPdfRenderer`).
- **Payment reversal** needs a second person: the request (`finance.payment_reversal_requests`) is decided through the
  generic `PAYMENT_REVERSAL` approval workflow, and the reversal posts a reversing journal.
- **Payment gateways:**
  - `PaymentGateway` port with two adapters: `FakePaymentGateway` (dev: a push is paid at once) and
    `AggregatorPaymentGateway`, a Selcom / AzamPay / ClickPesa-style skeleton (push request + signed callback).
  - The active one is chosen by `PAYMENT_GATEWAY_PROVIDER`.
- **Exam numbers:**
  - Issued by `ExaminationEligibilityService` in the examinations module, which reads fees only through
    `FinanceApi.getFeeStatus(es)`.
  - Driven by events: `PaymentConfirmedEvent` issues numbers; `PaymentReversedEvent` flags them for review.
- **Results:**
  - Grading systems, grade bands, divisions and assessment weights are school data (defaults on onboarding, then editable).
  - Computation (`ResultComputationService`) holds the examination row lock, can be re-run until publication, and only
    counts submitted marks.
  - Approval is per class (`result_approvals` keeps the history); publication covers the whole examination and sends an
    SMS per report card.
  - Report card PDFs and class bundles are rendered on request; the broadsheet is exported with Apache POI.
- **Payroll:**
  - Every statutory figure is a dated rate (`payroll.component_rates`), created as Tanzanian defaults when a school is registered.
  - Calculation is a pure `PayrollCalculator`; runs hold the run row lock.
  - Records keep a snapshot (name, department, bank account, item names) so payslips never change afterwards.
  - Approval needs a second person, through the `PAYROLL_APPROVAL` workflow.
  - `PayrollPaidEvent` carries the totals; accounting posts Dr salary expense / Cr bank and statutory liabilities.
- **SMS:**
  - Templates (system defaults in sw and en; schools can override them) feed a stored outbox, sent by a ShedLock
    job through `SmsProvider` (console / Beem Africa / Africa's Talking).
  - The OTP sender is an identity SPI (`identity.OtpSender`) implemented by communications.
  - Reminder jobs (`ReminderJobs`) send fee reminders, exam-schedule reminders to teachers and event reminders; each message has a
    source id so a re-run never sends it twice. Users switch optional messages off in *My notifications* (`communication_preferences`).
- **Accounting:**
  - One `PostingService` creates every journal; listeners react to `PaymentConfirmedEvent`, `PaymentReversedEvent`,
    `PayrollPaidEvent` and `ExpensePaidEvent`. A unique index on (source module, source id) makes posting idempotent.
  - Posted journals are immutable (DB trigger checks the balance); corrections are reversing journals. Closed periods refuse postings.
  - Reports are computed from posted journal lines only and share one `FinancialReport` shape for screen, PDF and Excel.
- **Approvals:** `audit.approval_workflows` / steps / requests / actions drive result publication, payment reversal, payroll and
  expenses. Each step needs a different user holding the step's role; the owning module reacts to `ApprovalDecidedEvent`.
  Workflows are editable per school (Approvals → Workflows); the top-bar bell shows what waits for the signed-in user.
- **Events:** events, announcements and holidays with audiences (ALL, PARENTS, STAFF, STUDENTS, CLASS, GRADE_LEVEL); the
  calendar merges events, holidays and examination days.
- **Portals:** parent and student endpoints live in the module that owns the data (`/api/v1/portal/students/{id}/…` in
  examinations, finance, timetable; overview / calendar / announcements in reporting). Access is one rule: the students
  module's `StudentOwnershipCheck`, applied with `@PortalAccess.ParentOrSelf` / `@PortalAccess.Parent`.
- **Dashboards:** the reporting module reads only the `reporting.v_*` views (V24) with explicit `school_id` filters, plus
  other modules' APIs. Results are cached in Redis for 2 minutes per school (`DashboardUseCase`); figures a viewer may not
  see (fees, salaries) are stripped per request, since the cache is per school, not per user.
- **PWA:** `public/manifest.webmanifest` + `public/sw.js` (production builds only). App shell and hashed assets are cached;
  portal JSON is network-first with a 6 s limit and falls back to the last saved copy offline. The private data cache is
  deleted on sign-out (`clearSession` → `CLEAR_PRIVATE`). Charts load lazily and do not animate (low-end phones).
- **Financial periods:** the monthly period is created with `INSERT … ON CONFLICT DO NOTHING`, so two payments posting
  the first journal of a month at the same moment no longer collide (before, one journal waited for a restart).
- **Hardening (Phase 9):** uploads are checked by content signature (`FileSignatures`); requests are limited in Redis
  per client address before the token check and per account after it (`RateLimitFilter`), and by nginx per address;
  nginx overwrites `X-Forwarded-For`, so clients cannot choose the address the API sees. The `prod` profile runs
  `ProductionReadinessCheck` on start-up. `/actuator/prometheus` has its own Basic credentials (`MetricsSecurityConfig`).
- **Performance:** V25 adds indexes for the lookups the application runs; Hibernate fetches lazy associations in batches
  of 50; list screens load related rows in bulk (payments with receipts and reversals, debtors' contacts), guarded by
  `QueryCountIntegrationTest`.
- **Releases:** migrations are additive and Flyway ignores unknown newer ones, so `deploy.sh` can roll back to the
  previous image after a failed health check (ADR 0004).

