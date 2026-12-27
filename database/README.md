# database (reference only)

**The live schema is defined by Flyway migrations in `backend/src/main/resources/db/migration/`.**
Files here are reference material and are never executed by the application.

- `schema_v2.sql`: the agreed v2 design in one file (identical to migrations V1–V15).

## Migrations

| Version | Content |
|---|---|
| V1 | Schemas (one per module) and `pgcrypto` |
| V2–V15 | Module tables, in foreign-key order: core → identity → hr → academics subjects → students → academics → examinations → finance → payroll → timetable → events → accounting → communications → audit |
| V16 | `core.number_sequences`, the per-school counters used by `NumberSequenceService` |
| V17 | `public.event_publication` (+ archive), the Spring Modulith event publication registry (transactional outbox) |

Rules: never edit an applied migration; every change is a new `V18__...` file. JPA runs with
`ddl-auto=validate`, so entities must match these tables exactly.

Balances are never stored: use the views `finance.v_invoice_balances` and `finance.v_student_balances`.
An ERD and the reporting views are added here as the reporting module is built.
