-- =====================================================================
-- 9. PAYROLL
-- =====================================================================
CREATE TABLE payroll.salary_structures (
    salary_structure_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id           UUID NOT NULL REFERENCES core.schools(school_id),
    structure_name      VARCHAR(150) NOT NULL,
    UNIQUE (school_id, structure_name)
);

CREATE TABLE payroll.salary_components (
    component_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),   -- ADDED: each school configures its own
    component_code   VARCHAR(30) NOT NULL,          -- ADDED: BASIC, HOUSING, PAYE, NSSF, WCF, SDL, HESLB, LOAN
    component_name   VARCHAR(100) NOT NULL,
    component_type   VARCHAR(30) NOT NULL CHECK (component_type IN ('EARNING','DEDUCTION','EMPLOYER_CONTRIBUTION')),
    calculation_type VARCHAR(30) NOT NULL CHECK (calculation_type IN ('FIXED','PERCENT_OF_BASIC','PERCENT_OF_GROSS','TAX_TABLE')),
    is_taxable       BOOLEAN NOT NULL DEFAULT TRUE,
    is_statutory     BOOLEAN NOT NULL DEFAULT FALSE, -- ADDED
    UNIQUE (school_id, component_code)
);

-- ADDED: effective-dated rates so statutory changes are data, not code
CREATE TABLE payroll.component_rates (
    rate_id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    component_id   UUID NOT NULL REFERENCES payroll.salary_components(component_id) ON DELETE CASCADE,
    effective_from DATE NOT NULL,
    effective_to   DATE,
    lower_bound    NUMERIC(14,2),                    -- tax bracket bounds (TAX_TABLE only)
    upper_bound    NUMERIC(14,2),
    fixed_amount   NUMERIC(14,2) NOT NULL DEFAULT 0, -- base tax for the bracket / fixed value
    rate_percent   NUMERIC(7,4) NOT NULL DEFAULT 0
);

-- ADDED: which components belong to a structure, with default amounts
CREATE TABLE payroll.salary_structure_components (
    structure_component_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    salary_structure_id    UUID NOT NULL REFERENCES payroll.salary_structures(salary_structure_id) ON DELETE CASCADE,
    component_id           UUID NOT NULL REFERENCES payroll.salary_components(component_id),
    default_amount         NUMERIC(14,2),
    UNIQUE (salary_structure_id, component_id)
);

CREATE TABLE payroll.employee_salary_assignments (
    assignment_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id         UUID NOT NULL REFERENCES hr.employees(employee_id),
    salary_structure_id UUID NOT NULL REFERENCES payroll.salary_structures(salary_structure_id),
    basic_salary        NUMERIC(14,2) NOT NULL CHECK (basic_salary >= 0),
    effective_from      DATE NOT NULL,
    effective_to        DATE
);

CREATE TABLE payroll.payroll_periods (
    period_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id   UUID NOT NULL REFERENCES core.schools(school_id),
    period_name VARCHAR(50) NOT NULL,                -- "January 2027"
    start_date  DATE NOT NULL,
    end_date    DATE NOT NULL,
    status      VARCHAR(30) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','CLOSED')),
    UNIQUE (school_id, start_date)
);

CREATE TABLE payroll.payroll_runs (
    payroll_run_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    period_id      UUID NOT NULL REFERENCES payroll.payroll_periods(period_id),
    run_number     SMALLINT NOT NULL DEFAULT 1,
    status         VARCHAR(30) NOT NULL DEFAULT 'DRAFT'
                   CHECK (status IN ('DRAFT','CALCULATED','APPROVED','PAID','CANCELLED')),
    processed_by   UUID REFERENCES identity.users(user_id),
    approved_by    UUID REFERENCES identity.users(user_id),
    approved_at    TIMESTAMPTZ,                      -- ADDED
    UNIQUE (period_id, run_number)
);

CREATE TABLE payroll.payroll_records (
    payroll_record_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payroll_run_id    UUID NOT NULL REFERENCES payroll.payroll_runs(payroll_run_id) ON DELETE CASCADE,
    employee_id       UUID NOT NULL REFERENCES hr.employees(employee_id),
    basic_salary      NUMERIC(14,2) NOT NULL,
    gross_salary      NUMERIC(14,2) NOT NULL,
    total_deductions  NUMERIC(14,2) NOT NULL,
    net_salary        NUMERIC(14,2) NOT NULL,
    payslip_url       TEXT,                          -- ADDED
    UNIQUE (payroll_run_id, employee_id),            -- one record per employee per run
    CHECK (net_salary = gross_salary - total_deductions)
);

CREATE TABLE payroll.payroll_record_items (
    item_id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payroll_record_id UUID NOT NULL REFERENCES payroll.payroll_records(payroll_record_id) ON DELETE CASCADE,
    component_id      UUID NOT NULL REFERENCES payroll.salary_components(component_id),
    amount            NUMERIC(14,2) NOT NULL,
    UNIQUE (payroll_record_id, component_id)
);

CREATE TABLE payroll.payroll_payments (
    payroll_payment_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payroll_record_id  UUID NOT NULL REFERENCES payroll.payroll_records(payroll_record_id),
    payment_reference  VARCHAR(100),
    amount             NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    payment_date       DATE NOT NULL,
    status             VARCHAR(30) NOT NULL DEFAULT 'PAID' CHECK (status IN ('PENDING','PAID','FAILED'))
);
