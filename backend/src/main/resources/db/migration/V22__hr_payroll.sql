-- =====================================================================
-- V22 — Phase 6: full HR (contracts, qualifications, documents, staff attendance, leave) and payroll.
-- Additions only; V4 and V10 stay unchanged.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. Employees: payment and statutory identifiers used by payroll.
-- ---------------------------------------------------------------------
ALTER TABLE hr.employees
    ADD COLUMN bank_name           VARCHAR(100),
    ADD COLUMN bank_account_number VARCHAR(50),
    ADD COLUMN tin_number          VARCHAR(30),
    ADD COLUMN nssf_number         VARCHAR(30);

-- ---------------------------------------------------------------------
-- 2. Contracts, qualifications, documents (children of the employee).
-- ---------------------------------------------------------------------
ALTER TABLE hr.employee_contracts
    ADD COLUMN notes      TEXT,
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now();
ALTER TABLE hr.employee_contracts ADD CONSTRAINT employee_contracts_status_check
    CHECK (status IN ('ACTIVE','ENDED','TERMINATED'));
ALTER TABLE hr.employee_contracts ADD CONSTRAINT employee_contracts_type_check
    CHECK (contract_type IN ('PERMANENT','CONTRACT','PART_TIME','PROBATION'));
ALTER TABLE hr.employee_contracts ADD CONSTRAINT employee_contracts_dates_check
    CHECK (end_date IS NULL OR end_date >= start_date);
CREATE UNIQUE INDEX uq_employee_active_contract ON hr.employee_contracts (employee_id) WHERE status = 'ACTIVE';

ALTER TABLE hr.employee_qualifications
    ADD COLUMN qualification_level VARCHAR(50);

ALTER TABLE hr.employee_documents
    ADD COLUMN file_name VARCHAR(255);

-- ---------------------------------------------------------------------
-- 3. Staff attendance and leave: listed per school, so they carry the school (tenant filter).
-- ---------------------------------------------------------------------
ALTER TABLE hr.employee_attendance ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE hr.employee_attendance a SET school_id = e.school_id FROM hr.employees e WHERE e.employee_id = a.employee_id;
ALTER TABLE hr.employee_attendance ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE hr.employee_attendance
    ADD COLUMN remarks     VARCHAR(255),
    ADD COLUMN recorded_by UUID REFERENCES identity.users(user_id);
CREATE INDEX ix_employee_attendance_school_date ON hr.employee_attendance (school_id, attendance_date);

ALTER TABLE hr.employee_leave_types ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE hr.employee_leave_requests ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE hr.employee_leave_requests r SET school_id = e.school_id FROM hr.employees e WHERE e.employee_id = r.employee_id;
ALTER TABLE hr.employee_leave_requests ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE hr.employee_leave_requests
    ADD COLUMN days          SMALLINT NOT NULL DEFAULT 0,
    ADD COLUMN reason        TEXT,
    ADD COLUMN requested_by  UUID REFERENCES identity.users(user_id),
    ADD COLUMN requested_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN decided_by    UUID REFERENCES identity.users(user_id),
    ADD COLUMN decided_at    TIMESTAMPTZ,
    ADD COLUMN decision_note TEXT;
CREATE INDEX ix_leave_requests_school ON hr.employee_leave_requests (school_id, approval_status, start_date);
CREATE INDEX ix_leave_requests_employee ON hr.employee_leave_requests (employee_id, start_date);

-- ---------------------------------------------------------------------
-- 4. Payroll set-up.
--    A DEDUCTION with is_taxable = FALSE is taken before PAYE (e.g. the employee's NSSF share);
--    is_taxable = TRUE deductions come out of pay after tax (HESLB, loans).
-- ---------------------------------------------------------------------
ALTER TABLE payroll.salary_components
    ADD COLUMN is_active  BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN sort_order SMALLINT NOT NULL DEFAULT 100;
CREATE INDEX ix_component_rates_component ON payroll.component_rates (component_id, effective_from);
ALTER TABLE payroll.component_rates ADD CONSTRAINT component_rates_dates_check
    CHECK (effective_to IS NULL OR effective_to >= effective_from);

ALTER TABLE payroll.salary_structures
    ADD COLUMN description VARCHAR(255),
    ADD COLUMN is_active   BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE payroll.employee_salary_assignments ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE payroll.employee_salary_assignments a SET school_id = e.school_id FROM hr.employees e WHERE e.employee_id = a.employee_id;
ALTER TABLE payroll.employee_salary_assignments ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE payroll.employee_salary_assignments ADD CONSTRAINT salary_assignments_dates_check
    CHECK (effective_to IS NULL OR effective_to >= effective_from);
CREATE INDEX ix_salary_assignments_employee ON payroll.employee_salary_assignments (employee_id, effective_from);

-- Components of one employee only (HESLB for loan beneficiaries, a salary advance, a special allowance).
CREATE TABLE payroll.employee_components (
    employee_component_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id             UUID NOT NULL REFERENCES core.schools(school_id),
    employee_id           UUID NOT NULL REFERENCES hr.employees(employee_id),
    component_id          UUID NOT NULL REFERENCES payroll.salary_components(component_id),
    amount                NUMERIC(14,2) CHECK (amount IS NULL OR amount >= 0),  -- NULL = use the component's rate
    effective_from        DATE NOT NULL,
    effective_to          DATE,
    note                  VARCHAR(255),
    CHECK (effective_to IS NULL OR effective_to >= effective_from)
);
CREATE INDEX ix_employee_components_employee ON payroll.employee_components (employee_id);

-- ---------------------------------------------------------------------
-- 5. Periods, runs, records (snapshots so a payslip never changes when set-up changes later).
-- ---------------------------------------------------------------------
ALTER TABLE payroll.payroll_periods ADD COLUMN working_days SMALLINT NOT NULL DEFAULT 22 CHECK (working_days > 0);

ALTER TABLE payroll.payroll_runs ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE payroll.payroll_runs r SET school_id = p.school_id FROM payroll.payroll_periods p WHERE p.period_id = r.period_id;
ALTER TABLE payroll.payroll_runs ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE payroll.payroll_runs
    ADD COLUMN created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN calculated_at     TIMESTAMPTZ,
    ADD COLUMN paid_by           UUID REFERENCES identity.users(user_id),
    ADD COLUMN paid_at           TIMESTAMPTZ,
    ADD COLUMN payment_date      DATE,
    ADD COLUMN payment_reference VARCHAR(100),
    ADD COLUMN notes             TEXT;
-- one live run per period (a cancelled run may be followed by a new one)
CREATE UNIQUE INDEX uq_payroll_live_run ON payroll.payroll_runs (period_id) WHERE status <> 'CANCELLED';

ALTER TABLE payroll.payroll_records
    ADD COLUMN school_id               UUID REFERENCES core.schools(school_id),
    ADD COLUMN employee_number         VARCHAR(50),
    ADD COLUMN employee_name           VARCHAR(310),
    ADD COLUMN department_name         VARCHAR(100),
    ADD COLUMN bank_name               VARCHAR(100),
    ADD COLUMN bank_account_number     VARCHAR(50),
    ADD COLUMN working_days            SMALLINT,
    ADD COLUMN unpaid_leave_days       NUMERIC(5,1) NOT NULL DEFAULT 0,
    ADD COLUMN unpaid_leave_deduction  NUMERIC(14,2) NOT NULL DEFAULT 0,
    ADD COLUMN taxable_income          NUMERIC(14,2) NOT NULL DEFAULT 0,
    ADD COLUMN employer_contributions  NUMERIC(14,2) NOT NULL DEFAULT 0;
UPDATE payroll.payroll_records r SET school_id = p.school_id
FROM payroll.payroll_runs p WHERE p.payroll_run_id = r.payroll_run_id;
ALTER TABLE payroll.payroll_records ALTER COLUMN school_id SET NOT NULL;
CREATE INDEX ix_payroll_records_employee ON payroll.payroll_records (employee_id);

ALTER TABLE payroll.payroll_record_items
    ADD COLUMN component_code VARCHAR(30),
    ADD COLUMN component_name VARCHAR(100),
    ADD COLUMN component_type VARCHAR(30),
    ADD COLUMN sort_order     SMALLINT NOT NULL DEFAULT 100;

ALTER TABLE payroll.payroll_payments ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE payroll.payroll_payments pp SET school_id = r.school_id
FROM payroll.payroll_records r WHERE r.payroll_record_id = pp.payroll_record_id;
ALTER TABLE payroll.payroll_payments ALTER COLUMN school_id SET NOT NULL;
CREATE UNIQUE INDEX uq_payroll_payment_record ON payroll.payroll_payments (payroll_record_id) WHERE status = 'PAID';

-- ---------------------------------------------------------------------
-- 6. SMS to each employee when salaries are paid.
-- ---------------------------------------------------------------------
INSERT INTO communications.notification_templates (school_id, template_name, channel, language_code, subject, message_body) VALUES
  (NULL, 'PAYROLL_PAID', 'SMS', 'sw', 'Mshahara',
   '{{school_name}}: {{employee_name}}, mshahara wa {{period_name}} wa {{currency}} {{net_amount}} umelipwa. Kumb: {{reference}}.'),
  (NULL, 'PAYROLL_PAID', 'SMS', 'en', 'Salary',
   '{{school_name}}: {{employee_name}}, your {{period_name}} salary of {{currency}} {{net_amount}} has been paid. Ref: {{reference}}.')
ON CONFLICT DO NOTHING;
