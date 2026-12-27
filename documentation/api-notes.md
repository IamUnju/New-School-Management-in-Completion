# API notes

## Conventions
- Base path `/api/v1`. JSON. Dates are ISO-8601 in `Africa/Dar_es_Salaam`. Money is a decimal string/number with
  scale 2 (never a float on the server); currency TZS unless the school says otherwise.
- Single objects: `{ "data": ..., "message"?: ..., "timestamp": ... }` (`ApiResponse`).
- Lists: `PageResponse` `{ content, page, size, totalElements, totalPages, first, last }`; query `page`, `size`
  (max 200), `sort=field,asc|desc` (whitelisted fields only).
- Errors: RFC 7807 `application/problem+json` with `type`, `title`, `status`, `detail`, and `errors` (field → message)
  for validation failures or `code` for business-rule violations.
- Auth: `Authorization: Bearer <access token>` (JWT HS256, 15 min). Authorities are permission codes.
- Super Administrator selects a school with `X-School-Id: <uuid>`.

- Request limits (Phase 9): per account, per anonymous address and per webhook caller, per minute. A refused
  request answers `429` problem+json with `Retry-After` and `X-RateLimit-*` headers. Details in `security.md`.
- Uploads are checked by content as well as by name: a mismatch answers `422` with `code: FILE_CONTENT`.

## Authentication (`/api/v1/auth`, public)
| Method | Path | Body | Response `data` |
|---|---|---|---|
| POST | `/auth/login` | `{ identifier, password }` (username or email, case-insensitive) | `LoginResponse` |
| POST | `/auth/refresh` | `{ refreshToken }` | `LoginResponse` (refresh token **rotates**; replaying an old one revokes all sessions) |
| POST | `/auth/logout` | `{ refreshToken }` | none (idempotent) |
| POST | `/auth/otp/request` | `{ phone }` | `{ expiresInSeconds }`: parents only; same answer for unknown numbers |
| POST | `/auth/otp/verify` | `{ phone, code }` | `LoginResponse` |
| POST | `/auth/password-reset/request` | `{ identifier }` (username, email or phone) | `{ expiresInSeconds }` |
| POST | `/auth/password-reset/confirm` | `{ identifier, code, newPassword }` | none (all sessions revoked) |

`LoginResponse` = `{ accessToken, accessTokenExpiresAt, refreshToken, user: { userId, username, displayName,
schoolId, schoolName, roles[], permissions[], superAdministrator } }`.

Limits: 10 failed sign-ins per identifier per 15 min → 429 with `Retry-After`; OTP codes live 5 min, 5 guesses,
max 3 codes per phone per 15 min with a 60 s cooldown. nginx additionally limits `/api/v1/auth/` per IP.
Permission changes apply on the next refresh (≤ 15 min) or immediately for users whose roles changed
(they are signed out).

## Account (`/api/v1/account`, any signed-in user)
`GET /account/me` (current roles/permissions), `POST /account/password` `{ currentPassword, newPassword }`.

## Platform (`/api/v1/platform/schools`, `SYSTEM_ADMINISTRATION`)
`GET` (search `q`, `active`, paging), `POST` onboard (school, levels, streams, first year + terms, administrator;
one transaction; publishes `SchoolRegisteredEvent`), `GET /code-availability?code=`, `GET /suggested-calendar?year=`,
`POST /{id}/suspend`, `POST /{id}/reactivate` (suspended schools cannot sign in).

## Core (`/api/v1/core`, current school)
| Area | Endpoints | Permission |
|---|---|---|
| School | `GET /school` (any member), `PUT /school`, `GET/PUT /school/settings` | `CORE_SCHOOL_VIEW` / `CORE_SCHOOL_MANAGE` |
| Calendar | `GET/POST /academic-years`, `PUT /academic-years/{id}`, `POST /academic-years/{id}/activate|close`, `POST /academic-years/{id}/terms`, `PUT /terms/{id}`, `POST /terms/{id}/activate|close` | view: `CORE_ACADEMIC_STRUCTURE_VIEW`, change: `CORE_ACADEMIC_STRUCTURE_MANAGE` |
| Levels | `GET/POST /education-levels`, `PUT /education-levels/{id}`, `POST /education-levels/{id}/grade-levels`, `PUT /grade-levels/{id}` | same |
| Streams | `GET/POST /streams`, `PUT/DELETE /streams/{id}` | same |
| Classes | `GET /classes?academicYearId&gradeLevelId`, `POST /classes`, `POST /classes/generate`, `PUT /classes/{id}` | same |
| Classrooms | `GET/POST /classrooms`, `PUT/DELETE /classrooms/{id}` | same |

## Identity (`/api/v1/identity`, current school)
Users: `GET /users?q&active&roleId`, `GET /users/{id}` (`IDENTITY_USER_VIEW`); `POST /users`, `PUT /users/{id}`,
`PUT /users/{id}/roles`, `POST /users/{id}/activate|deactivate|reset-password` (`IDENTITY_USER_MANAGE`).
Roles: `GET /roles`, `GET /permissions` (`IDENTITY_ROLE_VIEW`); `POST /roles`, `PUT/DELETE /roles/{id}` (`IDENTITY_ROLE_MANAGE`).
Escalation rules: platform permissions never go into school roles; you can only grant permissions you hold
(except the self-service `PORTAL_PARENT_ACCESS` / `PORTAL_STUDENT_ACCESS`); nobody changes their own roles or
deactivates themselves. Usernames are unique across all schools and stored lower-case.

## Students (`/api/v1/students`, current school)
| Area | Endpoints | Permission |
|---|---|---|
| List / profile | `GET /students?q&academicYearId&classId&gradeLevelId&status&gender&page&size&sort`, `GET /students/{id}` | `STUDENT_VIEW` |
| Admission | `POST /students` (details, optional `admissionNumber`, `classId`, `boarder`, address, 1–6 guardians) | `STUDENT_ADMIT` |
| Details | `PUT /students/{id}`, `PUT /students/{id}/address`, `POST /students/{id}/status` (ACTIVE/SUSPENDED) | `STUDENT_MANAGE` |
| Leaving | `POST /students/{id}/leave` (TRANSFERRED_OUT or DROPPED, reason required) | `STUDENT_TRANSFER` |
| Photo | `PUT /students/{id}/photo` (multipart `file`; JPEG/PNG/WebP ≤ 5 MB), `GET`, `DELETE` | view / `STUDENT_MANAGE` |
| Guardians | `POST /students/{id}/guardians`, `PUT|DELETE /students/{id}/guardians/{guardianId}`; `GET /students/guardians?q`, `GET|PUT /students/guardians/{id}`, `GET /students/guardians/{id}/students` | `STUDENT_MANAGE` / `STUDENT_VIEW` |
| Portal accounts | `POST /students/guardians/{id}/portal-account` (parent, signs in by phone + SMS code), `POST /students/{id}/portal-account` | `STUDENT_MANAGE` + `IDENTITY_USER_MANAGE` |
| Enrollment | `GET /students/{id}/enrollments`, `POST` (enroll / re-admit; `STUDENT_ADMIT`), `PUT /enrollments/{eid}` (boarding) | `STUDENT_VIEW` / as noted |
| Transfers | `GET /students/{id}/transfers`, `POST` (class in the same year) | `STUDENT_VIEW` / `STUDENT_TRANSFER` |
| Documents | `GET/POST /students/{id}/documents` (multipart `file` + `documentType`; PDF/image ≤ 10 MB), `GET|DELETE /documents/{docId}` | `STUDENT_VIEW` / `STUDENT_MANAGE` |
| Medical | `GET/POST /students/{id}/medical-records`, `PUT|DELETE /{recordId}` | `STUDENT_MEDICAL_VIEW` (+ `STUDENT_MANAGE` to change) |
| Discipline | `GET/POST /students/{id}/disciplinary-records`, `PUT|DELETE /{recordId}` | `STUDENT_VIEW` / `STUDENT_DISCIPLINE_MANAGE` |
| Attendance | `GET|POST /students/attendance/register?classId&date`, `GET /students/{id}/attendance?from&to` | `STUDENT_ATTENDANCE_TAKE` / `STUDENT_ATTENDANCE_VIEW` |
| Promotion | `POST /students/promotions/preview`, `POST /students/promotions` | `STUDENT_PROMOTE` |
| Import | `GET /students/import/template`, `POST /students/import?commit&academicYearId` (multipart `file`, .xlsx or .csv) | `STUDENT_IMPORT` |

Rules: admission numbers are `{SCHOOL_CODE}/{YEAR}/{NNNN}` unless given; the first (or chosen) guardian is the
primary contact and exactly one stays primary; a guardian with the same phone and name is reused for siblings.
Attendance is one row per student per day, never for a future date or outside the class's academic year;
`StudentAbsentEvent` is published only when a student newly becomes ABSENT. Promotion closes each ACTIVE
enrollment as PROMOTED / REPEATED / GRADUATED / WITHDRAWN and creates the next year's enrollment (next grade by
sequence number, same stream if it exists); students already enrolled next year are skipped, so a run can be
repeated. Import is all-or-nothing: `commit=false` only validates and returns a row/column report.
Events: `StudentAdmittedEvent`, `StudentEnrolledEvent`, `StudentAbsentEvent` (listeners arrive with finance and
communications). Teachers may take attendance for any class until HR class-teacher records exist (Phase 3).

## HR (`/api/v1/hr`): employees, departments, positions
Employees: `GET /employees?q&status&departmentId&teachersOnly`, `GET /employees/{id}` (`HR_EMPLOYEE_VIEW`);
`POST /employees` (number `{SCHOOL}/EMP/{NNNN}`; include `teacher` for teaching staff), `PUT /employees/{id}`,
`PUT|DELETE /employees/{id}/teacher-profile`, `POST /employees/{id}/status` (`HR_EMPLOYEE_MANAGE`);
`POST /employees/{id}/login` creates a login with the Teacher role (`HR_EMPLOYEE_MANAGE` + `IDENTITY_USER_MANAGE`).
Departments and positions: `GET/POST /departments`, `POST /departments/defaults`, `PUT /departments/{id}`,
`GET/POST /positions`, `PUT /positions/{id}`. Class teachers (core `PUT /core/classes/{id}`) must be active employees;
only the class teacher (or someone with `STUDENT_MANAGE`) can save that class's attendance register.

## Academics (`/api/v1/academics`; view `ACADEMICS_VIEW`, change `ACADEMICS_MANAGE`)
| Area | Endpoints |
|---|---|
| Defaults | `POST /setup/defaults` (also run automatically when a school is registered) |
| Subjects | `GET/POST /subjects`, `PUT /subjects/{id}` |
| Curriculum | `GET/POST /curriculums`, `GET/PUT /curriculums/{id}`, `PUT /curriculums/{id}/subjects` (grade, subject, compulsory), `DELETE /curriculums/{id}/subjects?gradeLevelId&subjectId` |
| Combinations | `GET/POST /combinations`, `PUT/DELETE /combinations/{id}` (at least two principal subjects) |
| Class subjects | `GET /class-subjects?academicYearId&classId`, `POST /class-subjects`, `POST /class-subjects/generate` (compulsory curriculum subjects + A-Level combination subjects), `PUT/DELETE /class-subjects/{id}` |
| Teachers | `GET /teachers?academicYearId` (weekly load), `GET /teacher-assignments?academicYearId&employeeId&classId`, `POST /teacher-assignments` (replaces the current teacher of that term), `DELETE /teacher-assignments/{id}` |
| Student subjects | `GET /enrollments/{id}/subjects`, `PUT /enrollments/{id}/electives`, `PUT /enrollments/{id}/combination` (`STUDENT_MANAGE` or `ACADEMICS_MANAGE`) |
| Activity calendar | `GET/POST /calendars`, `PUT/DELETE /calendars/{id}`, `POST /calendars/{id}/publish|unpublish`, `POST /calendars/{id}/items`, `PUT|DELETE /calendars/{id}/items/{itemId}` |

## Timetable (`/api/v1/timetable`; view `TIMETABLE_VIEW`, change `TIMETABLE_MANAGE`, publish `TIMETABLE_PUBLISH`)
| Area | Endpoints |
|---|---|
| School day | `GET/POST /periods`, `POST /periods/defaults`, `PUT/DELETE /periods/{id}` (school-wide or per education level) |
| Rooms | `GET/PUT /room-availability/{classroomId}` |
| Generation | `POST /versions/generate` (202, background), `GET /jobs/{jobId}` (progress, best score, warnings), `POST /jobs/{jobId}/stop` |
| Versions | `GET /versions?academicYearId`, `GET/PUT/DELETE /versions/{id}`, `POST /versions/{id}/publish` (the previous published one of the term is archived) |
| Views | `GET /versions/{id}/grid?view=CLASS|TEACHER|ROOM&targetId`, `GET /versions/{id}/pdf?...`, `GET /my` (signed-in teacher) |
| Edits (drafts) | `POST /versions/{id}/entries`, `PUT /entries/{entryId}` (move), `DELETE /entries/{entryId}` — 422 `TIMETABLE_CLASH` on any clash |
| Absences (published) | `GET /exceptions?date`, `POST /entries/{entryId}/exceptions` (date on the lesson's weekday; replacement must be free), `DELETE /exceptions/{id}` |

## Finance (`/api/v1/finance`)
Permissions: view `FINANCE_VIEW`; fee setup `FINANCE_FEE_MANAGE`; invoices and optional fees `FINANCE_INVOICE_MANAGE`;
discounts and scholarships `FINANCE_DISCOUNT_MANAGE`; payments `FINANCE_PAYMENT_VIEW` / `FINANCE_PAYMENT_CREATE`;
approving reversals `FINANCE_PAYMENT_REVERSE`.
- `GET|POST /categories`, `PUT|DELETE /categories/{id}`, `POST /categories/load-defaults`. `appliesTo`: ALL, BOARDERS,
  DAY_SCHOLARS or OPTIONAL. Optional fees are charged only to subscribed students.
- `GET /structures?academicYearId=`, `POST /structures`, `PUT|DELETE /structures/{id}` (DRAFT only),
  `POST /structures/{id}/activate|archive|duplicate`, `POST /structures/copy {fromAcademicYearId, toAcademicYearId}`.
  - One ACTIVE structure per year and grade level; activating a new one archives the old one.
  - An item without `termId` is an annual charge, billed on the student's first invoice of the year.
- `GET|POST /scholarships`, `PUT|DELETE /scholarships/{id}`.
- Per student, under `/students/{studentId}`:
  - `GET /fees`: fee profile, which creates the account and its control number on first use.
  - `GET /statement`
  - `POST /optional-fees` and `DELETE /optional-fees/{id}`
  - `POST /discounts` and `DELETE /discounts/{id}`
  - `POST /scholarships` and `PUT /scholarships/{id}/end?date=`
- `POST /invoices/generate {termId, classId?, studentId?}` is idempotent; it returns created / alreadyInvoiced /
  withoutStructure / nothingToBill. The daily job (06:15) does the same for the active term once it has started.
- `GET /invoices` (filters yearId, termId, status, studentId, classId, q), `GET /invoices/{id}`,
  `POST /invoices/{id}/cancel {reason}` (only without payments; audited).
- `GET /payment-methods`.
- `POST /payments {studentId, amount, paymentMethodId, reference?, paymentDate?, payerName?, payerPhone?}`:
  - the reference is optional for cash only
  - `422 DUPLICATE_PAYMENT` if the same method and reference already exist
  - the money is allocated to the oldest unpaid invoice first; any remainder stays as credit for the next invoice
- `GET /payments`, `GET /payments/{id}`, `GET /payments/{id}/receipt` (PDF).
- `POST /payments/mobile {studentId, amount, phone, methodCode}` sends a USSD push. With the FAKE gateway it is paid at once.
- Reversals:
  - Request: `POST /payments/{id}/reversal-requests {reason}`.
  - Decide: `GET /reversal-requests?status=`, then `POST /reversal-requests/{id}/approve {note?}` or `POST /reversal-requests/{id}/reject {note}`.
  - The approver must be a different person.
  - Approval reverses the payment, removes its allocations, re-applies credit, writes a REVERSE audit entry and
    publishes `PaymentReversedEvent`.
- `GET /debtors?classId=&minBalance=&minDaysOverdue=&page=&size=`: ageing buckets (not due, 1–30, 31–60, 61–90, over 90
  days past the due date), largest balance first.
- Numbers:
  - Invoices `{CODE}-INV-{YEAR}-{NNNNN}`, receipts `{CODE}-RCT-{YEAR}-{NNNNNN}`.
  - Control numbers: `{CODE}{NNNNNN}{Luhn check digit}`, permanent per student and unique across schools.

### Payment webhook (public): `POST /api/v1/payments/webhooks/{provider}`
- The body is signed with HMAC-SHA256 using `PAYMENT_WEBHOOK_SECRET`. The hex digest goes in the `X-Signature` header;
  a `sha256=` prefix is accepted. Missing or wrong signature → 401.
- Body: `{"transactionId","reference":"<control number>","amount","phone","payerName","channel":"MPESA|MIXX|AIRTEL|HALOPESA|GEPG|BANK|CASH","result":"SUCCESS|FAILED","paidAt"?}`.
  Aggregator names `transid`, `utilityref` and `msisdn` are also accepted.
- Answers `{"status":"RECORDED|DUPLICATE|IGNORED"}`. A repeated callback for the same channel and transaction id changes
  nothing. An unknown control number → 422.
- Development example (dev secret `dev-webhook-secret`):
  `BODY='{"transactionId":"T1","reference":"<control>","amount":"50000","channel":"MPESA","result":"SUCCESS"}'`,
  then `curl -H "X-Signature: $(printf %s "$BODY" | openssl dgst -sha256 -hmac dev-webhook-secret | cut -d' ' -f2)" -H 'Content-Type: application/json' -d "$BODY" http://localhost/api/v1/payments/webhooks/FAKE`.

## Examinations (`/api/v1/examinations`): life cycle, fee clearance, numbers
- `GET /?academicYearId=`, `POST /` (PLANNED, with a general rule: 100% paid, arrears included), `PUT|DELETE /{id}`.
- `PUT /{id}/status {status}`: one step forward at a time. REGISTRATION_OPEN issues numbers at once to every cleared
  student (`EXAMINATION_MANAGE`).
- `PUT /{id}/clearance-rules {rules:[{gradeLevelId?, minimumPercentPaid, includeArrears}]}` (`EXAMINATION_CLEARANCE_MANAGE`).
  The grade level's own rule wins over the general rule. Fee status is read only through `FinanceApi.getFeeStatus`:
  - `percentPaid` = paid / billed for the term
  - with arrears = paid / (billed + earlier unpaid balances)
- `POST /{id}/re-evaluate`.
- `GET /{id}/candidates?classId=&filter=ALL|WITH_NUMBER|WITHOUT_NUMBER|REVIEW&q=`.
- `POST /{id}/numbers/override {studentId, reason}` (`EXAMINATION_NUMBER_OVERRIDE`; audited as OVERRIDE).
- `GET /numbers/review`.
- `PUT /numbers/{id}/review {decision: KEEP|CANCEL, reason}`. After a reversal a number is flagged for review, never
  deleted.
- `GET /students/{studentId}/numbers`.
- Numbers:
  - Format `{CODE}-{YEAR}-T{TERM}-{GRADE_CODE}-{NNNN}`, with the sequence per examination and grade level.
  - They are issued automatically on `PaymentConfirmedEvent` while the exam is REGISTRATION_OPEN or IN_PROGRESS.
  - Issuing holds a lock on the examination row, so concurrent payments never produce duplicates.

## Grading, assessments and results (Phase 5)

Grading is school data. Each education level has one active grading system: percentage bands or competency grades, points, divisions over the best N subjects, and whether positions are given. Assessment types carry a default weight plus a weight per education level. New schools get Tanzanian defaults from a `SchoolRegisteredEvent` listener; older schools use `POST /examinations/grading/defaults`, which is idempotent.

- **Grading** (`/api/v1/examinations/grading`; view `EXAMINATION_VIEW`, change `EXAMINATION_MANAGE`):
  - `GET /systems`; `PUT /systems/{id}` replaces the bands and divisions. Bands must cover 0–100 without overlapping, e.g. 74.99 then 75.
  - `GET|POST /assessment-types`, `PUT /assessment-types/{id}` (code fixed; `levelWeights` per education level).
  - `POST /defaults`.
- **Assessments** (`/api/v1/assessments`; `EXAMINATION_MARKS_ENTER` for the teacher's own class subjects, `EXAMINATION_MANAGE` for all):
  - `GET /teaching?termId=` lists the user's class subjects for the term.
  - `GET ?termId=&classSubjectId=`, `POST`, `PUT /{id}`, `DELETE /{id}` (only while no marks exist).
  - `POST /{id}/publish` makes it visible to students; `POST /{id}/close`.
  - `POST /{id}/attachment` (multipart `file`, at most 10 MB) and `GET /{id}/attachment`; `GET /{id}/submissions/{studentId}` downloads a student's work.
  - Main-examination types cannot be created here; papers come from the examination.
- **Marks:**
  - `GET /{id}/marks` returns the sheet: every student of the class; on papers, the examination number and `eligible`.
  - `PUT /{id}/marks` saves drafts. Each row is `{studentId, status: DRAFT|ABSENT|EXEMPT, marks | competencyGrade, comment}`.
  - `POST /{id}/marks/submit` requires every eligible student to have a mark, or be Absent or Exempt.
  - `POST /{id}/marks/reopen` needs `EXAMINATION_MANAGE`.
  - Paper marks need an ACTIVE examination number (`NO_EXAMINATION_NUMBER`); marks are locked once results are published.
- **Examination subjects and papers** (`/api/v1/examinations/{id}`):
  - `GET|PUT /subjects` (maximum and pass marks).
  - `POST /papers` creates one paper per class subject that studies each subject; re-running never duplicates.
  - `GET|POST /schedule`, `PUT|DELETE /schedule/{sid}`: a class or room cannot sit two papers at once.
- **Results** (`/api/v1/examinations/{id}/results`):
  - `GET` gives the status per class.
  - `POST /compute` needs `EXAMINATION_MANAGE` or `EXAMINATION_RESULTS_APPROVE`. It runs only while the examination is IN_PROGRESS or MARKING, under the examination row lock, and can be re-run until publication.
  - `GET /classes/{classId}` (broadsheet), `/classes/{classId}/broadsheet.xlsx`, `/classes/{classId}/report-cards.pdf`.
  - `POST /classes/{classId}/approve` and `/reject` (`{reason}`) need `EXAMINATION_RESULTS_APPROVE`.
  - `POST /publish` needs `EXAMINATION_RESULTS_PUBLISH`. Every class with results must be approved; the examination becomes RESULTS_PUBLISHED and an SMS goes to each primary contact.
- **Report cards:**
  - `GET /api/v1/report-cards/{id}` and `/pdf`.
  - `PUT /api/v1/report-cards/{id}/comments` takes `{type: CLASS_TEACHER|HEAD_TEACHER|SUBJECT_TEACHER, subjectId?, text}`; empty text removes the comment.
  - `GET /api/v1/examinations/students/{studentId}/report-cards` returns the published history.
- **Student** (`/api/v1/my/assignments`, `PORTAL_STUDENT_ACCESS`, own class only):
  - `GET` lists the student's assignments.
  - `POST /{id}/submission` (multipart `file`) works while the assignment is open and up to its due date.
  - `GET /{id}/attachment`, `GET /{id}/submission`.

**How results are computed:**
- **Counted marks:** SUBMITTED marks of the term's continuous assessments, this examination's papers, and papers of earlier examinations of the same term.
- **Converting marks:** every mark becomes marks ÷ maximum × 100.
- **Subject result:** Σ (average % of each assessment type × that type's weight for the level) ÷ Σ weights of the types that have marks.
- **Competency grading:** the average of the grade points, then the nearest grade.
- **Overall result:** the average of the subject percentages, its grade, and the division from the best N subjects' points. Whether fewer points is better is read from the bands. With fewer than N subjects there is no division.
- **Positions:** given per class (overall and per subject) and per grade level. Ties share a position (1, 2, 2, 4). Pre-primary has no positions.

## HR records, attendance and leave (Phase 6, `/api/v1/hr`)

- **Employees** carry payment details: `bankName`, `bankAccountNumber`, `tinNumber`, `nssfNumber`.
- **Contracts:**
  - `GET|POST /employees/{id}/contracts`. A new contract ends the active one the day before it starts; fixed-term contracts need an end date.
  - `POST /employees/{id}/contracts/{cid}/end`.
  - `GET /contracts/expiring` lists contracts ending within 60 days.
- **Qualifications:** `GET|POST /employees/{id}/qualifications`, `DELETE /employees/{id}/qualifications/{qid}`.
- **Documents:** `GET|POST /employees/{id}/documents` (multipart `file`, `documentType`; at most 10 MB), plus `GET|DELETE /employees/{id}/documents/{docId}`.
- **Staff attendance:**
  - `GET /attendance?date=` returns everyone employed; staff on approved leave are pre-filled as ON_LEAVE.
  - `PUT /attendance` saves the day and needs `HR_ATTENDANCE_MANAGE`; future days are refused.
  - `GET /attendance/summary?from=&to=`.
- **Leave:**
  - `GET|POST /leave-types`, `PUT /leave-types/{id}`, `POST /leave-types/defaults`. Defaults: Annual 28, Sick 63, Maternity 84, Paternity 3, Compassionate 4, Unpaid 30.
  - `POST /leave-requests` with an empty `employeeId` is a request for yourself; HR may record leave for anyone. Days are counted Monday–Friday; a request may not exceed the year's balance or overlap other leave.
  - `GET /leave-requests?status=`.
  - `POST /leave-requests/{id}/approve|reject` needs `HR_LEAVE_APPROVE` and never the employee's own request. `POST /leave-requests/{id}/cancel` works for the employee or HR, before the leave starts.
  - `GET /employees/{id}/leave-balances?year=` and `GET /my/leave?year=`.

## Payroll (Phase 6, `/api/v1/payroll`; view `PAYROLL_VIEW`, prepare `PAYROLL_MANAGE`, approve and pay `PAYROLL_APPROVE`)

- **Set-up:**
  - `POST /defaults` is idempotent. It creates BASIC, HOUSING, TRANSPORT, NSSF 10%, PAYE (resident monthly table), HESLB 15% of basic, LOAN, NSSF employer 10%, WCF 0.5% and SDL 3.5%, effective 2023-07-01, plus the "Standard" structure.
  - `GET|POST /components`, `PUT /components/{id}`: rates are dated rows. Tax brackets must be contiguous and periods may not overlap.
  - `GET|POST /structures`, `PUT /structures/{id}`.
- **Salaries:**
  - `GET /employees`, `GET /employees/{id}`.
  - `POST /employees/{id}/assignments` sets structure, basic and start date; the previous assignment ends the day before.
  - `POST /employees/{id}/components` adds the employee's own items (HESLB, loan, allowance). An empty amount uses the component's rate.
  - `POST /employees/{id}/components/{cid}/end`.
- **Months and runs:**
  - `GET|POST /periods`: working days default to Monday–Friday; `PUT /periods/{id}/working-days` changes them.
  - `POST /periods/{id}/runs`: one live run per month.
  - `POST /runs/{id}/calculate`: re-runnable until approval, holds the run row lock, returns warnings.
  - `POST /runs/{id}/approve` must come from a different person than the one who calculated; `POST /runs/{id}/reopen`.
  - `POST /runs/{id}/pay` takes `{paymentDate, reference}`. It closes the month, records payments, sends one SMS per employee and publishes `PayrollPaidEvent` with totals by component for Phase 7 accounting.
  - `POST /runs/{id}/cancel`.
- **Documents:**
  - `GET /runs/{id}/records`, `GET /records/{id}` and `/records/{id}/payslip` (PDF), `GET /runs/{id}/payslips` (all payslips in one PDF).
  - `GET /runs/{id}/bank-file` (CSV, approved or paid runs only).
  - `GET /runs/{id}/statutory` and `/statutory.csv`.
  - `GET /employees/{id}/payslips` (paid history).

**How pay is calculated:**
- **Basic pay:** basic × (working days − approved unpaid leave days) ÷ working days.
- **Gross pay:** that basic plus earnings.
- **Taxable income:** taxable earnings minus pre-tax deductions (the employee's NSSF share).
- **PAYE:** from the bracket table.
- **Net pay:** gross minus all deductions, including after-tax ones such as HESLB and loans.
- **Employer contributions** are worked out on gross pay and are not deducted from the employee.

## Communications (`/api/v1/communications`)
- `GET /messages?type=&status=&q=` (`COMMUNICATIONS_SEND`): the outbox with each recipient's status. Phone numbers are
  partly masked.
- `POST /recipients/{id}/retry`.
- `GET /templates`, `PUT /templates {name, channel, languageCode, subject?, body}` (`COMMUNICATIONS_TEMPLATE_MANAGE`)
  saves the school's own version. `DELETE /templates/{id}` returns to the default text.
- Automatic SMS go to the student's primary contact:
  - `INVOICE_ISSUED`, `PAYMENT_RECEIVED` and `EXAM_NUMBER_ISSUED`
  - queued after the source transaction commits, and queued once only (per type and source id)
  - sent every 15 s by the outbox job, with retries backing off at 1, 2, 4 … minutes (5 attempts)
  - recipients' communication preferences are respected
- Providers: `SMS_PROVIDER=console|beem|africastalking`.
- Sign-in and password-reset codes are sent straight through the provider, never stored in the outbox.

## Audit (`/api/v1/audit`, `AUDIT_VIEW`)
`GET /activity-logs?module&entityType&entityId&userId&action&from&to` with old/new values.

## Portals (Phase 8, `/api/v1/portal`)

Parent and student self-service. Every per-student endpoint is annotated `@PortalAccess.ParentOrSelf` (or `.Parent`):
the caller needs `PORTAL_PARENT_ACCESS` **and** a guardian link to the student (`students.student_guardians`, guardian
with that login), or `PORTAL_STUDENT_ACCESS` **and** to be that student. The rule is the students module's
`StudentOwnershipCheck` (target type `STUDENT`). Anything else answers 403; staff permissions do not open the portal.

| Method | Path | Notes |
|---|---|---|
| GET | `/portal/children` | the parent's children (or the student themself, `self: true`) with their class this year |
| GET | `/portal/students/{studentId}/overview` | class, attendance this term, fee balance / term % paid, exam numbers, published result trend, next 5 calendar items |
| GET | `/portal/students/{studentId}/calendar?from&to` | events for the child's audience, holidays, the class's exam papers (max 120 days) |
| GET | `/portal/students/{studentId}/announcements` | active announcements for ALL / PARENTS / STUDENTS / the class / the grade |
| GET | `/portal/students/{studentId}/report-cards` | **published** report cards only, newest first, with subject lines |
| GET | `/portal/students/{studentId}/report-cards/{id}/pdf` | 404 unless the card is the student's and published |
| GET | `/portal/students/{studentId}/assignments` | read-only list of the term's assignments (students hand in via `/my/assignments`) |
| GET | `/portal/students/{studentId}/timetable` | published timetable of the student's class (404 when none is published) |
| GET | `/portal/students/{studentId}/fees` | statement (balance, credit, invoices, payments) + mobile-money networks |
| GET | `/portal/students/{studentId}/payments/{paymentId}/receipt` | receipt PDF; 404 when the payment belongs to another student |
| POST | `/portal/students/{studentId}/payments/mobile` | **parents only**: `{amount ≥ 100, phone, methodCode}` → USSD push for the child's control number |

## Dashboards (Phase 8, `/api/v1/dashboards`)

Read-only, from the `reporting.v_*` views (migration V24) and other modules' public APIs. Cached in Redis
(`sms:cache:dashboards::<board>:<schoolId>`, 2 minutes).

| Path | Permission | Content |
|---|---|---|
| `/dashboards/school` | `DASHBOARD_VIEW` or `REPORTING_VIEW` | students (gender, boarders, by level / grade), attendance today + last 14 school days, term fees and collection by grade, staff, latest published examination class averages, events in the next 14 days. Fee figures are removed unless the viewer has `FINANCE_VIEW`. |
| `/dashboards/finance` | `FINANCE_VIEW` (or `REPORTING_VIEW` + `FINANCE_PAYMENT_VIEW`) | collected today / month / term, 30-day daily collections, by method, collection rate by grade, debtors ageing (not due, 1–30, 31–60, 61–90, 90+), cash position from the ledger, expenses paid this month |
| `/dashboards/hr` | `HR_EMPLOYEE_VIEW` | headcount (teaching / non-teaching, department, status, gender), staff attendance today, on leave today, pending leave, contracts ending in 60 days, last 6 payroll runs. Salaries removed unless the viewer has `PAYROLL_VIEW`. |

## Permission catalogue
Seeded by migration `V18__seed_permissions_and_system_roles.sql` (66 codes, grouped by module). Default roles
per school: School Administrator, Head Teacher, Academic Officer, Teacher, Accountant, HR Officer, Parent,
Student, Librarian, Storekeeper (`identity.DefaultRole`); schools may edit them or add their own.
