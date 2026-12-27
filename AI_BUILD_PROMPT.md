# School Management System — AI Code Generation Prompts (v2)

How to use this file:
1. Put the 15 Flyway migration files (from `flyway_migrations.zip`) in `backend/src/main/resources/db/migration/`
   and attach them (or `schema_v2.sql`, which is the same thing in one file) together with this file in every AI sssion.
2. Paste **Part A (Master Context)** first, every time you start a new chat or session.
3. Then paste **one phase prompt from Part B at a time**. Build, run, test and commit before the next phase.
4. With an AI coding agent (Claude Code, Cursor, Copilot agent), save Part A as `CLAUDE.md` / `AGENTS.md`
   in the repo root so it loads automatically.

---

## PART A — MASTER CONTEXT PROMPT (paste first, every session)

```
You are a senior full-stack engineer and software architect. You are helping me build a production-grade,
multi-school School Management System for Tanzania covering Baby Class to Advanced Level (Form 6).
Write complete, compiling, runnable code: no placeholders, no "// TODO implement", no pseudo-code.
Output long files in full. When you change an existing file, show the full new file.

### 1. Technology stack (fixed — do not substitute)
Backend
- Java 21, Spring Boot (latest stable), Maven
- Spring Web (REST), Spring Data JPA (Hibernate), Spring Validation
- Spring Security with JWT access tokens (15 min) + refresh tokens (stored hashed in identity.user_sessions)
- PostgreSQL 16, schema managed ONLY by Flyway (spring.jpa.hibernate.ddl-auto=validate)
- Redis: caching (Spring Cache), OTP storage, rate limiting, distributed locks for scheduled jobs (ShedLock)
- Background/scheduled jobs: Spring @Scheduled + ShedLock; heavy jobs @Async on a bounded executor
- Spring Modulith: verifies module boundaries in a test, and its JDBC Event Publication Registry persists
  domain events (transactional outbox) so no event is lost if a listener fails; incomplete events are retried
- MapStruct for DTO mapping; Lombok only for boilerplate
- Spring Boot Actuator (health, metrics); springdoc-openapi (Swagger UI at /swagger-ui); Spring Mail
- File storage: MinIO (S3-compatible) behind a FileStoragePort, with a local-disk adapter for development
  (student photos, documents, assignment submissions, report cards, receipts, payslips)
- PDFs: Thymeleaf HTML templates rendered with OpenHTMLtoPDF; Excel export with Apache POI
- Timetable generation: Timefold Solver
- Tests: JUnit 5, Mockito, Spring Boot Test, Testcontainers (PostgreSQL + Redis)

Frontend
- React + TypeScript + Vite; React Router; TanStack Query (server state only); Zustand (client state only,
  e.g. auth session, selected child, UI); React Hook Form + Zod
- Tailwind CSS + shadcn/ui components, TanStack Table for data tables, Lucide React icons;
  responsive, small bundle, fast on low-end Android phones
- Axios client with JWT refresh interceptor; Recharts for charts
- i18n English + Kiswahili (react-i18next); all user-facing text via translation keys
- Portals by role: Super Administrator, School Administrator, Head Teacher, Academic Officer, Teacher,
  Accountant, HR Officer, Parent, Student, Librarian, Storekeeper. Parent portal installable as a PWA.

Infrastructure
- Docker + docker-compose (api, web, postgres, redis, minio, nginx); Ubuntu Linux target; nginx reverse proxy, HTTPS
- Later: Prometheus + Grafana monitoring (via Actuator/Micrometer)
- GitHub Actions: build + test on every PR; build and push Docker images on main; deploy workflow later
- All configuration via environment variables; provide .env.example; never hardcode secrets

### 2. Architecture: modular monolith + pragmatic Clean Architecture
One deployable Spring Boot application, one PostgreSQL database, one PostgreSQL schema per module.
No microservices until there is a real reason.

2.1 Repository layout (monorepo)
school-management-system/
├── backend/            Spring Boot app (Flyway migrations in src/main/resources/db/migration/)
├── frontend/           React app
├── infrastructure/     docker/ (Dockerfiles), nginx/, backup/ (backup-postgres.sh), monitoring/ (later),
│                       environments/ (development, staging, production)
├── database/           reference only: ERD, reporting views, README (NOT the live migrations)
├── documentation/      architecture decisions (ADRs), API notes, user guides
├── scripts/            dev helper scripts (reset db, seed demo school, run all tests)
├── .github/workflows/  CI/CD
├── docker-compose.yml, .env.example, .gitignore, README.md

2.2 Backend packages (base package: com.schoolmanagement — or my own reverse domain if I give one)
com.schoolmanagement/
├── SchoolManagementApplication.java
├── shared/             cross-cutting code only, no business rules:
│   ├── domain/         BaseEntity (UUIDv7 id), AuditableEntity, Money helpers, DomainEvent marker
│   ├── web/            ApiResponse, PageResponse, global exception handler (RFC 7807), pagination
│   ├── security/       SecurityConfig, jwt/, authorization/ (permission evaluator), tenant/ (TenantContext,
│   │                   Hibernate tenant filter), CurrentUser
│   ├── storage/        FileStoragePort + MinIO and local adapters
│   ├── numbering/      NumberSequenceService (admission/invoice/receipt/exam/journal numbers)
│   └── config/         OpenApi, Jackson, CORS, Async, Scheduler/ShedLock, Redis, Clock
└── one package per module, DIRECTLY under the base package (required for Spring Modulith detection):
    core, identity, students, academics, examinations, finance, hr, payroll, timetable, events,
    accounting, communications, audit, reporting

2.3 Modules and the data they own (module package = DB schema)
| Module         | DB schema      | Owns                                                                       |
|----------------|----------------|----------------------------------------------------------------------------|
| core           | core           | schools, settings, academic years/terms, education & grade levels, streams, classes, classrooms |
| identity       | identity       | users, roles, permissions, sessions, profiles, authentication              |
| students       | students       | students, guardians, enrollments, transfers, documents, medical, attendance, discipline |
| academics      | academics      | subjects, curriculum, class subjects, combinations, electives, teacher assignments, academic calendar |
| examinations   | examinations   | grading, assessments, marks, examinations, eligibility, exam numbers, results, report cards |
| finance        | finance        | fee structures, invoices, payments, allocations, receipts, reversals, discounts, scholarships |
| hr             | hr             | employees, departments, positions, contracts, qualifications, leave, staff attendance |
| payroll        | payroll        | salary structures/components/rates, periods, runs, records, payslips, payments |
| timetable      | timetable      | periods, versions, entries, exceptions, room availability, Timefold solver |
| events         | events         | school events, audiences, participants, announcements, holidays            |
| accounting     | accounting     | chart of accounts, periods, journals, income, expenses, budgets            |
| communications | communications | templates, notification outbox, recipients, logs, preferences, SMS/email adapters |
| audit          | audit          | activity logs, record changes, approval workflows                          |
| reporting      | (none)         | read-only: cross-module reports and dashboards via SQL views / read queries; never writes |

2.4 Internal layout of EVERY module (example: students)
students/
├── StudentsApi.java              PUBLIC: the only interface other modules may call (queries + commands)
├── events/                       PUBLIC: events this module publishes (e.g. StudentEnrolledEvent, records)
├── domain/
│   ├── model/                    entities + value objects with business behaviour (JPA-annotated, see rule)
│   ├── repository/               Spring Data repository interfaces
│   ├── service/                  domain services (rules spanning several entities)
│   └── exception/
├── application/
│   ├── usecase/                  one class per use case: AdmitStudentUseCase, EnrollStudentUseCase,
│   │                             TransferStudentUseCase, PromoteStudentsUseCase ...
│   ├── dto/request, dto/response
│   ├── mapper/                   MapStruct
│   ├── port/                     outbound ports to other modules or external systems
│   └── StudentsApiImpl.java      implements StudentsApi by delegating to use cases
└── infrastructure/
    ├── web/                      REST controllers (thin) under /api/v1/...
    ├── adapter/                  implementations of ports (calls to other modules' Api, gateways)
    └── job/                      scheduled jobs of this module

Pragmatic Clean Architecture rule: domain entities MAY carry JPA annotations (no separate persistence
entity + mapper per table — with ~120 tables that doubles the code for little gain). But domain classes
must not depend on web, controllers, DTOs, other modules, or external SDKs. Business rules live in domain
models and domain services, orchestration in use cases, technical code in infrastructure.

2.5 Module communication rules
- A module never touches another module's tables, repositories, entities or internal packages.
  It calls the other module's public XxxApi, or reacts to its published events.
- Cross-module references in entities are plain UUID fields (UUID studentId), never @ManyToOne across modules.
- The reporting module is the only exception allowed to READ across schemas, through SQL views, read-only.
- Events are published inside the transaction and delivered after commit via Spring Modulith
  (@ApplicationModuleListener); the event publication registry stores them so failures are retried.
  Listeners must be idempotent.
- Events: StudentAdmittedEvent, StudentEnrolledEvent, InvoiceIssuedEvent, PaymentConfirmedEvent,
  PaymentReversedEvent, ExaminationCreatedEvent, ExaminationNumberIssuedEvent, MarksSubmittedEvent,
  ResultsApprovedEvent, ResultsPublishedEvent, PayrollApprovedEvent, PayrollPaidEvent, ExpensePaidEvent,
  StudentAbsentEvent, EventCreatedEvent.
- A Spring Modulith verification test (ApplicationModules.of(...).verify()) must pass in CI.

2.6 Frontend structure (one app, portals by permission)
frontend/src/
├── app/          App.tsx, router/ (AppRouter, ProtectedRoute, PermissionGuard), providers/ (Auth, Query, Theme, I18n)
├── core/         api/ (axiosClient, endpoints, types), auth/, permissions/, hooks/, utils/, constants/
├── components/   ui/ (shadcn), forms/, tables/ (TanStack Table wrappers), charts/, dialogs/, navigation/
├── layouts/      AppLayout (sidebar built from the user's permissions), ParentLayout (mobile-first), AuthLayout
├── features/     one folder per backend module: authentication, dashboard, school, students, academics,
│                 examinations, finance, human-resources, payroll, timetable, events, accounting,
│                 communications, reports — each with api/, components/, hooks/, pages/, types/, validation/, index.ts
├── portals/      admin, teacher, parent, student, finance: route definitions + home pages that compose features
├── locales/      en/, sw/
└── main.tsx
Navigation and route access come from permissions, not hardcoded role names.

### 3. Database rules
- The database is defined by the attached Flyway migrations V1__create_schemas.sql … V15__create_audit_tables.sql
  (same content as schema_v2.sql). Use them unchanged. They are ordered by foreign-key dependency
  (core → identity → hr → academics subjects → students → academics → examinations → finance → payroll →
  timetable → events → accounting → communications → audit); do not reorder.
  All later changes go into new migrations (V16__..., V17__...). Never edit an applied migration.
  Add migrations for core.number_sequences and the Spring Modulith event_publication table.
- Reference data: global data (permissions, payment methods) is seeded by a migration. Per-school defaults
  (education levels, grade levels Baby Class → Form 6, grading systems, assessment types and weights,
  fee categories, salary components, chart of accounts, notification templates, default roles) have
  school_id, so they are created by a SchoolOnboardingUseCase when a new school is registered — not by SQL seeds.
- JPA entities must match the schema exactly (@Table(schema = "...")). Primary keys are UUID; generate
  UUIDv7 in Java (time-ordered) before insert.
- Human-readable numbers (admission_number, employee_number, invoice_number, receipt_number,
  examination_number, journal reference_number) are generated by a NumberSequenceService using a
  per-school, per-type counter with row locking (add a migration for core.number_sequences).
- Multi-tenancy: the current school_id comes from the JWT. Every query on a school-owned table is filtered
  by school_id (Hibernate @Filter enabled per request); child tables are checked through their parent.
  Super Administrator can switch school. Write tests proving one school cannot read or change another's data.
- Money and marks: BigDecimal (scale 2), currency TZS by default (core.schools.currency_code). Never double.
- Balances are NEVER stored or edited: use finance.v_invoice_balances and finance.v_student_balances.
- Financial and examination operations that must not duplicate (payment posting, allocation, exam-number
  issue, result computation, payroll calculation, journal posting) run in a transaction with
  SELECT ... FOR UPDATE on the parent row (student fee account, examination, payroll run).
- Dates in Africa/Dar_es_Salaam; stored as timestamptz. Phone numbers normalised to E.164 (+255...).

### 4. Business rules (implement exactly)
Identity & access
- A user can have many roles; permissions are configurable rows (identity.permissions, role_permissions).
  Authorization uses permission codes (e.g. @PreAuthorize("hasAuthority('FINANCE_PAYMENT_REVERSE')")),
  never hardcoded role names. Seed the default roles with sensible permissions.
- Ownership checks: a teacher only works with class subjects assigned to them (academics.teacher_assignments);
  a parent only sees their own children (students.student_guardians); a student only sees their own data.
- Login with username/email + password; parents can log in with phone + OTP (OTP in Redis, 5-minute TTL,
  rate limited). Refresh tokens rotate on use; logout revokes the session.

Academic structure
- education_levels (Pre-primary, Primary, Ordinary Secondary, Advanced Secondary) → grade_levels
  (Baby Class, Middle Class, Standard 1..7, Form 1..6) → classes (one per grade level + stream + academic year,
  e.g. Form 1A 2027) with a class teacher.
- Enrollment history is never overwritten: one students.student_enrollments row per student per year.
  Year-end promotion creates new enrollments in the next grade level (by sequence_number); repeaters are flagged
  first; the final grade graduates. Transfers between classes are recorded in student_transfers.
- A-Level students are enrolled with a subject combination (combination_id). O-Level electives are recorded
  in academics.student_subject_selections. Compulsory subjects come from curriculum_subjects.

Examinations & results
- Grading is data-driven per education level: grading_systems (PERCENTAGE or COMPETENCY, best_n_subjects,
  uses_positions), grade_scales, division_scales. Nothing about grades, points or divisions is hardcoded.
- Not every assessment is out of 100: always convert marks_obtained / maximum_marks to a percentage.
- Teachers save marks as DRAFT, then SUBMIT. Baby Class uses competency_grade instead of marks.
- Term result per subject = Σ over assessment types (average % of that type × weight for the student's level
  from examinations.assessment_weights). Main-exam papers are assessments linked to an examination.
- Result computation (re-runnable): student_results (percentage, grade, points, subject position) and
  report_cards (average, total points, division from best N subjects, class and grade-level positions,
  attendance). Ties share the same position. Pre-primary has no positions.
- Results go PENDING → APPROVED (result_approvals, by an authorised user) → PUBLISHED. Parents and students
  see results and report cards only after publish. Report cards are generated as PDFs.
- Historical results are kept so parents can compare performance across terms and years.

Fees → examination number (key automation)
- At term start a job issues invoices for every active enrollment from the ACTIVE fee structure of the
  student's grade level: items with applies_to ALL, BOARDERS (if is_boarder), DAY_SCHOLARS (if not boarder),
  OPTIONAL (only if in finance.student_optional_fees). Apply fee_discounts and student_scholarships into
  discount_amount. Idempotent: never two active invoices for the same student and term.
- Each student has a finance.student_fee_accounts row with a permanent control_number used as the payment
  reference for mobile money and bank.
- Payments arrive by (a) payment-aggregator webhook — verify signature, idempotent on
  (payment_method_id, payment_reference) — or (b) manual entry by the Accountant. Providers sit behind a
  PaymentGateway interface with a FakePaymentGateway for development and an adapter skeleton for an
  aggregator (Selcom / AzamPay / ClickPesa style: push USSD request + callback).
- Allocation: oldest unpaid invoice first, then the current one; one payment can cover many invoices and one
  invoice can receive many payments (finance.payment_allocations). Update invoice status
  (ISSUED / PARTIALLY_PAID / PAID). Generate a receipt (number + PDF) for every confirmed payment.
- Reversal: only with permission, mandatory reason, row in payment_reversals, status REVERSED, allocations
  removed, accounting reversal journal, audit log, and re-check of exam eligibility.
- Exam numbers are issued by an ExaminationEligibilityService in the examinations module (not inside finance).
  It reads fee status ONLY through FinanceApi.getFeeStatus(studentId, academicYearId, termId)
  (billed, paid, arrears, percent paid). It is triggered by PaymentConfirmedEvent, PaymentReversedEvent,
  a change to clearance rules, opening exam registration, and a manual "re-evaluate" action.
  For each examination in REGISTRATION_OPEN / IN_PROGRESS: find the clearance rule (grade-level specific
  first, else the general one). If percent paid (including arrears when include_arrears) ≥ minimum_percent_paid
  and the student has no exam number, issue one: {SCHOOL_CODE}-{YEAR}-T{TERM}-{GRADE_CODE}-{4-digit sequence},
  issued_via AUTO_PAYMENT, then publish ExaminationNumberIssuedEvent (SMS to the primary contact).
  A reversal never silently deletes an issued number: it flags it for Head Teacher review.
- Head Teacher can issue by MANUAL_OVERRIDE with a mandatory reason (audited).
- Marks for main-examination papers can only be entered for students holding an ACTIVE exam number.

HR & payroll
- All workers (teaching and non-teaching) are hr.employees; teachers also have hr.teacher_profiles.
- Salary = basic (employee_salary_assignments) + structure components. Statutory items (PAYE tax table, NSSF,
  WCF, SDL, HESLB) are salary_components with effective-dated payroll.component_rates — never hardcoded.
- Payroll run: DRAFT → CALCULATED → APPROVED → PAID. One payroll_record per employee per run, with items.
  Unpaid leave reduces pay. Payslip PDFs. Paid run posts a journal and notifies employees.

Timetable
- Inputs: class_subjects.periods_per_week / double_periods / requires_room_type, teacher_assignments,
  timetable.periods per education level (breaks excluded), classrooms + room_availability,
  teacher_profiles.max_periods_per_week.
- Hard constraints: no class, teacher or room double-booked (also enforced by DB unique indexes); exact periods
  per week; practicals in matching room types; respect room availability.
- Soft constraints: spread subjects over the week; avoid the same subject twice a day; heavy subjects in the
  morning; balance teacher load.
- Solver result saved as a DRAFT version; manual edits with clash validation; publish (one published per term).
  Exceptions (teacher absent → replacement) for specific dates. Views/PDF per class, teacher, room.

Events & communication
- School events and announcements with audiences (ALL, PARENTS, STAFF, STUDENTS, CLASS, GRADE_LEVEL), holidays.
  Parents see events, exam schedules, holidays and announcements relevant to their children.
- Notifications use templates (Kiswahili and English) and an outbox: notifications + notification_recipients
  (QUEUED); a job sends via SmsProvider (adapters: Beem Africa, Africa's Talking, console for dev) with retries
  and backoff; results written to notification_logs. Respect communication_preferences.
- Automatic messages: invoice issued, fee due reminders (7 days and 1 day before due date, then weekly while
  overdue), payment received, exam number issued, exam schedule reminders to teachers, results published,
  student absent, event reminders, payroll processed.

Accounting (double entry)
- Journals are the single source of truth for financial reports. Source documents post journals through one
  PostingService; never create parallel totals:
  confirmed fee payment → Dr Cash/Bank/Mobile-money, Cr Fee income (or Fees receivable if invoices are accrued);
  payment reversal → reversing journal; paid payroll → Dr Salary expense, Cr Bank and statutory liabilities;
  paid expense → Dr Expense category account, Cr Cash/Bank; other income → Dr Cash, Cr Income category account.
- A posted journal must balance (enforced by DB trigger) and cannot be edited, only reversed.
  One posting per source document (unique index on source_module + source_id).
- Expense flow: expense_request → approval → expense_record → expense_payment → journal.
- Closed financial periods reject new postings.
- Reports: income statement, balance sheet, cash flow, expense report, budget vs actual, revenue analysis,
  fee collection rate by grade level, debtors ageing. Export to PDF and Excel.

Audit & approvals
- Every create/update/delete of sensitive data (marks, results, fees, payments, discounts, salaries, journals,
  exam overrides, permissions) writes audit.activity_logs + audit.record_changes (old/new JSONB).
- Approval workflows (audit.approval_workflows/steps/requests/actions) drive: result publication,
  payment reversal, payroll approval, expense approval. Each step requires a user with the step's role.

### 5. Code quality
- Thin controllers, logic in services, validation on every request DTO, RFC 7807 ProblemDetail errors,
  pagination/sorting/filtering on every list endpoint, REST under /api/v1.
- Never expose entities through the API: request/response DTOs only.
- Tests mirror the module structure (src/test/java/.../<module>/domain, application, integration):
  unit tests for every business rule above (grading, divisions, positions, invoice generation, allocation,
  eligibility, exam number, reversal, payroll, journal posting); integration tests with Testcontainers;
  API tests (MockMvc); security tests (permissions and school isolation); workflow tests for complete
  processes, especially: enrollment → invoice → payment → eligibility → exam number → SMS queued.
- Every phase ends with: list of files created/changed, commands to run, and how to test manually.

Acknowledge these rules briefly, then wait for the phase instruction.
```

---

## PART B — PHASE PROMPTS (paste one at a time, after Part A)

### Phase 0 — Project skeleton & infrastructure
```
Phase 0: project skeleton.
- Monorepo layout exactly as in section 2.1, including README files for database/, documentation/, scripts/.
- Backend: pom.xml with dependencies managed by the Spring Boot parent (no hand-pinned versions except where
  needed), application.yml + application-dev.yml + application-test.yml + application-prod.yml,
  Flyway with the attached V1–V15 migrations plus V16 (number sequences) and V17 (event_publication),
  the shared/ package (section 2.2), the 14 module packages with the empty layout of section 2.4 and a
  package-info.java each, UUIDv7 generator, Actuator health, OpenAPI, Redis + ShedLock, async executor,
  MinIO + local FileStoragePort adapters, Spring Modulith verification test.
- Frontend: Vite + TS + Tailwind + shadcn/ui + Router + TanStack Query + Zustand + i18n (en, sw), the folder
  layout of section 2.6, permission-based sidebar, Axios client.
- docker-compose: api, web, postgres, redis, minio, nginx with healthchecks and volumes.
- CI: backend tests (Testcontainers), frontend lint + type-check + build.
```

### Phase 1 — Foundation (core + identity + audit)
```
Phase 1: Foundation.
- core: schools, academic years, terms, education levels, grade levels, streams, classes (per year, with class
  teacher), classrooms, school settings. Setup wizard for a new school with Tanzanian defaults
  (levels and grade levels from Baby Class to Form 6).
- identity: users, roles, permissions, role_permissions, user_roles, sessions, profiles; JWT login/refresh/logout;
  parent phone + OTP login; password reset by OTP; seed roles and permissions; permission-based authorization.
- Tenant filter by school_id and isolation tests. NumberSequenceService (migration for core.number_sequences).
- audit: activity log + record changes via an AOP aspect / entity listener.
- Frontend: login (password + OTP), school setup wizard, academic structure screens, users/roles/permissions.
```

### Phase 2 — Student management
```
Phase 2: students module.
- Students (photo, documents, addresses, medical records), guardians, student_guardians (one primary contact),
  admission with automatic admission number, enrollment per year, transfers, disciplinary records.
- Daily attendance by class teacher (one tap per student) + StudentAbsentEvent.
- Bulk import students/guardians from Excel/CSV with a validation report.
- Year-end promotion (preview → confirm) with repeaters and graduation.
- Frontend: student list/search, admission form, student profile with tabs (details, guardians, enrollment
  history, documents, medical, attendance, discipline), attendance screen, promotion screen.
```

### Phase 3 — Academic management & timetable
```
Phase 3: academics + timetable modules.
- Subjects, curriculums, curriculum levels/subjects, class subjects (periods per week, double periods,
  room type), subject combinations, O-Level elective selections, teacher assignments, academic calendar.
- HR minimum needed here: employees, departments, positions, teacher profiles (full HR comes in Phase 6).
- Timetable with Timefold Solver: constraints from the master context, ConstraintVerifier tests, async solving
  with progress, draft versions, manual edit with clash checks, publish, exceptions/replacement teachers,
  views and PDFs per class, teacher and room.
```

### Phase 4 — Finance & examination eligibility
```
Phase 4: finance module + exam numbers.
- Fee categories, fee structures per grade level and year (copy from last year), structure items per term,
  optional fees, discounts, scholarships, student fee accounts with control numbers.
- Term invoice generation job (idempotent) + InvoiceIssuedEvent.
- PaymentGateway interface, FakePaymentGateway, aggregator adapter skeleton, signed idempotent webhook,
  manual payment entry, allocation (oldest first), receipts (PDF), reversals with approval.
- examinations: examinations, examination clearance rules, automatic exam-number issuing on
  PaymentConfirmedEvent with row locking, manual override.
- communications minimum: templates + outbox + SmsProvider (console + Beem/Africa's Talking adapter) so
  invoice, payment and exam-number SMS work now.
- Frontend: fee setup, invoices, student statement, record payment, receipts, debtors with ageing,
  exam clearance rules, exam numbers list with override dialog.
- Tests: allocation, balances, clearance, exam-number format and uniqueness under concurrent payments.
```

### Phase 5 — Examinations & results
```
Phase 5: examinations module.
- Grading systems, grade scales, division scales, assessment types and per-level weights (seed defaults for
  pre-primary competency, primary, O-Level, A-Level).
- Assessments (assignments with instructions/attachments/due dates, tests), online assignment submission,
  mark entry grid with DRAFT/SUBMIT, competency entry for Baby Class, main-exam papers restricted to students
  with exam numbers, examination subjects and schedules.
- Result computation service, approval workflow, publish, report card PDFs (single and bulk per class),
  class broadsheet export, report card comments.
- Frontend: teacher mark entry, assignment marking, results review and approval, report card preview.
- Unit tests for every grading type, divisions (best N), positions with ties.
```

### Phase 6 — HR & payroll
```
Phase 6: hr + payroll modules.
- Full HR: employees, contracts, qualifications, documents, staff attendance, leave types and leave requests
  with approval.
- Payroll: salary structures and components, effective-dated component rates (PAYE table, NSSF, WCF, SDL, HESLB),
  salary assignments, payroll periods, runs (DRAFT → CALCULATED → APPROVED → PAID), records and items,
  unpaid-leave deduction, payslip PDFs, bank payment CSV, statutory summaries, PayrollPaidEvent.
- Tests for gross, each deduction type, PAYE bracket calculation and net pay.
```

### Phase 7 — Accounting, notifications & approvals
```
Phase 7: accounting + full communications + approval workflows.
- Chart of accounts (seed a school template), financial periods (open/close), PostingService with posting rules
  from the master context, listeners for payment, reversal, payroll and expense events, income records,
  expense requests → approval → records → payments, budgets and budget items.
- Reports: income statement, balance sheet, cash flow, expense report, budget vs actual, revenue analysis;
  PDF and Excel export.
- All automatic notifications and reminder schedules; communication preferences; bulk SMS screen.
- Generic approval workflow engine used by result publication, payment reversal, payroll and expenses.
- Events module: school events, audiences, participants, announcements, holidays, calendar views.
```

### Phase 8 — Portals & analytics
```
Phase 8: parent, student and teacher portals + dashboards.
- Parent (PWA): switch between children; per child: class, attendance %, balance (debt to pay), pay now,
  exam number, published results with trend charts across terms/years and per subject, report card downloads,
  invoices and receipts, timetable, assignments, events, holidays, announcements. Kiswahili by default.
- Student: timetable, assignments (submit), published results.
- Teacher: today's timetable, marks pending, assignments to mark, my classes.
- Dashboards (Admin/Head, Accountant, HR) with Recharts; cache dashboard queries in Redis (short TTL).
- PWA: manifest, service worker, offline cache of last-viewed data; optimise for slow 3G.
```

### Phase 9 — Hardening & deployment
```
Phase 9: production readiness.
- OWASP review, file upload limits/type checks, rate limits, CORS, security headers.
- Performance: indexes for slow queries, N+1 checks, caching.
- Nightly pg_dump backups with retention and restore instructions.
- Production docker-compose with nginx + HTTPS (Let's Encrypt), logging, healthchecks.
- GitHub Actions deploy to an Ubuntu server over SSH. Final README with architecture and automations.
```

---

## PART C — Useful follow-up prompts

- **Fix errors:** `Here is the build/test error and the related files. Find the root cause, explain it in two sentences, then give the full corrected files.`
- **Review:** `Review this module against the master context (module boundaries, tenant filter, audit, BigDecimal, permissions, locking, tests). List violations, then fix them.`
- **Continue cut-off output:** `Continue exactly where you stopped, starting from the beginning of the last incomplete file.`
- **Add a feature:** `Add <feature> to the <module> module following the master context. Include Flyway migration, backend, frontend and tests.`
