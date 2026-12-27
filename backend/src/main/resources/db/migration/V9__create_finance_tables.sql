-- =====================================================================
-- 8. FINANCE — school fees & payments
-- =====================================================================
CREATE TABLE finance.fee_categories (
    category_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID NOT NULL REFERENCES core.schools(school_id),
    category_name VARCHAR(100) NOT NULL,             -- Tuition, Transport, Meals, Boarding, Uniform
    category_code VARCHAR(30)  NOT NULL,
    applies_to    VARCHAR(20) NOT NULL DEFAULT 'ALL'
                  CHECK (applies_to IN ('ALL','BOARDERS','DAY_SCHOLARS','OPTIONAL')),   -- ADDED
    UNIQUE (school_id, category_code)
);

CREATE TABLE finance.fee_structures (
    fee_structure_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    academic_year_id UUID NOT NULL REFERENCES core.academic_years(academic_year_id),
    grade_level_id   UUID NOT NULL REFERENCES core.grade_levels(grade_level_id),
    structure_name   VARCHAR(150) NOT NULL,
    effective_from   DATE NOT NULL,
    effective_to     DATE,
    status           VARCHAR(30) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','ACTIVE','ARCHIVED'))
);
CREATE UNIQUE INDEX uq_active_fee_structure ON finance.fee_structures (academic_year_id, grade_level_id)
    WHERE status = 'ACTIVE';

CREATE TABLE finance.fee_structure_items (
    item_id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    fee_structure_id UUID NOT NULL REFERENCES finance.fee_structures(fee_structure_id) ON DELETE CASCADE,
    category_id      UUID NOT NULL REFERENCES finance.fee_categories(category_id),
    term_id          UUID REFERENCES core.academic_terms(term_id),   -- ADDED: NULL = annual charge
    amount           NUMERIC(14,2) NOT NULL CHECK (amount >= 0),
    due_date         DATE,
    UNIQUE NULLS NOT DISTINCT (fee_structure_id, category_id, term_id)
);

-- ADDED: optional services a student subscribes to (transport route, meals)
CREATE TABLE finance.student_optional_fees (
    student_optional_fee_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id              UUID NOT NULL REFERENCES students.students(student_id),
    category_id             UUID NOT NULL REFERENCES finance.fee_categories(category_id),
    academic_year_id        UUID NOT NULL REFERENCES core.academic_years(academic_year_id),
    UNIQUE (student_id, category_id, academic_year_id)
);

CREATE TABLE finance.student_fee_accounts (
    account_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id     UUID NOT NULL UNIQUE REFERENCES students.students(student_id),
    currency_code  VARCHAR(5) NOT NULL DEFAULT 'TZS',
    control_number VARCHAR(50) UNIQUE,               -- ADDED: permanent payment reference for mobile money / bank
    account_status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE' CHECK (account_status IN ('ACTIVE','CLOSED'))
);

CREATE TABLE finance.fee_invoices (
    invoice_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id       UUID NOT NULL REFERENCES students.students(student_id),
    account_id       UUID NOT NULL REFERENCES finance.student_fee_accounts(account_id),
    academic_year_id UUID NOT NULL REFERENCES core.academic_years(academic_year_id),
    term_id          UUID REFERENCES core.academic_terms(term_id),
    invoice_number   VARCHAR(50) NOT NULL UNIQUE,
    invoice_date     DATE NOT NULL DEFAULT CURRENT_DATE,
    due_date         DATE,
    total_amount     NUMERIC(14,2) NOT NULL CHECK (total_amount >= 0),  -- = sum of items, set at issue, never edited
    status           VARCHAR(30) NOT NULL DEFAULT 'ISSUED'
                     CHECK (status IN ('DRAFT','ISSUED','PARTIALLY_PAID','PAID','CANCELLED'))
);
CREATE UNIQUE INDEX uq_invoice_student_term ON finance.fee_invoices (student_id, academic_year_id, term_id)
    WHERE status <> 'CANCELLED';

CREATE TABLE finance.fee_invoice_items (
    invoice_item_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_id      UUID NOT NULL REFERENCES finance.fee_invoices(invoice_id) ON DELETE CASCADE,
    category_id     UUID NOT NULL REFERENCES finance.fee_categories(category_id),
    description     VARCHAR(200),
    quantity        NUMERIC(10,2) NOT NULL DEFAULT 1,
    unit_amount     NUMERIC(14,2) NOT NULL,
    discount_amount NUMERIC(14,2) NOT NULL DEFAULT 0,  -- ADDED: discounts/scholarships applied
    total_amount    NUMERIC(14,2) NOT NULL CHECK (total_amount >= 0)
);

CREATE TABLE finance.payment_methods (
    payment_method_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    method_name       VARCHAR(50) NOT NULL UNIQUE,   -- M-Pesa, Mixx by Yas, Airtel Money, HaloPesa, Bank, Cash, GePG
    provider          VARCHAR(50),                   -- aggregator used, e.g. SELCOM, AZAMPAY, CLICKPESA
    is_active         BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE finance.payments (
    payment_id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id         UUID NOT NULL REFERENCES core.schools(school_id),
    student_id        UUID NOT NULL REFERENCES students.students(student_id),
    payment_reference VARCHAR(100) NOT NULL,         -- provider transaction ID or bank slip number
    amount            NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    payment_date      TIMESTAMPTZ NOT NULL DEFAULT now(),
    payment_method_id UUID NOT NULL REFERENCES finance.payment_methods(payment_method_id),
    payer_phone       VARCHAR(30),                   -- ADDED
    payer_name        VARCHAR(150),                  -- ADDED
    received_by       UUID REFERENCES identity.users(user_id),   -- ADDED: NULL when automatic (webhook)
    status            VARCHAR(30) NOT NULL DEFAULT 'CONFIRMED'
                      CHECK (status IN ('PENDING','CONFIRMED','FAILED','REVERSED')),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (payment_method_id, payment_reference)    -- a callback can never be recorded twice
);
CREATE INDEX ix_payments_student ON finance.payments (student_id, payment_date);

CREATE TABLE finance.payment_allocations (
    allocation_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id       UUID NOT NULL REFERENCES finance.payments(payment_id),
    invoice_id       UUID NOT NULL REFERENCES finance.fee_invoices(invoice_id),
    allocated_amount NUMERIC(14,2) NOT NULL CHECK (allocated_amount > 0),
    UNIQUE (payment_id, invoice_id)
);

CREATE TABLE finance.payment_receipts (
    receipt_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id     UUID NOT NULL UNIQUE REFERENCES finance.payments(payment_id),
    receipt_number VARCHAR(50) NOT NULL UNIQUE,
    issued_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    file_url       TEXT
);

CREATE TABLE finance.payment_reversals (
    reversal_id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id         UUID NOT NULL UNIQUE REFERENCES finance.payments(payment_id),
    reversal_reference VARCHAR(100) NOT NULL,
    reason             TEXT NOT NULL,
    reversed_by        UUID NOT NULL REFERENCES identity.users(user_id),
    reversed_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE finance.fee_discounts (
    discount_id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id       UUID NOT NULL REFERENCES students.students(student_id),
    category_id      UUID REFERENCES finance.fee_categories(category_id),  -- NULL = whole invoice
    academic_year_id UUID REFERENCES core.academic_years(academic_year_id), -- ADDED: NULL = every year
    discount_type    VARCHAR(20) NOT NULL CHECK (discount_type IN ('PERCENTAGE','FIXED')),
    discount_value   NUMERIC(14,2) NOT NULL CHECK (discount_value > 0),
    reason           TEXT,                           -- ADDED: sibling, staff child ...
    approved_by      UUID REFERENCES identity.users(user_id)
);

CREATE TABLE finance.scholarships (
    scholarship_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    scholarship_name VARCHAR(150) NOT NULL,
    scholarship_type VARCHAR(20) NOT NULL CHECK (scholarship_type IN ('FULL','PERCENTAGE','FIXED')),
    value            NUMERIC(14,2),                  -- ADDED: % or amount
    sponsor_name     VARCHAR(150)                    -- ADDED
);

CREATE TABLE finance.student_scholarships (
    student_scholarship_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id             UUID NOT NULL REFERENCES students.students(student_id),
    scholarship_id         UUID NOT NULL REFERENCES finance.scholarships(scholarship_id),
    effective_from         DATE NOT NULL,
    effective_to           DATE
);

-- Outstanding balance is DERIVED, never stored or typed in
CREATE VIEW finance.v_invoice_balances AS
SELECT i.invoice_id,
       i.student_id,
       i.academic_year_id,
       i.term_id,
       i.due_date,
       i.total_amount,
       COALESCE(SUM(pa.allocated_amount) FILTER (WHERE p.status = 'CONFIRMED'), 0)                  AS paid_amount,
       i.total_amount - COALESCE(SUM(pa.allocated_amount) FILTER (WHERE p.status = 'CONFIRMED'), 0) AS balance
FROM finance.fee_invoices i
LEFT JOIN finance.payment_allocations pa ON pa.invoice_id = i.invoice_id
LEFT JOIN finance.payments p             ON p.payment_id = pa.payment_id
WHERE i.status <> 'CANCELLED'
GROUP BY i.invoice_id;

CREATE VIEW finance.v_student_balances AS
SELECT student_id,
       SUM(total_amount) AS total_billed,
       SUM(paid_amount)  AS total_paid,
       SUM(balance)      AS total_balance
FROM finance.v_invoice_balances
GROUP BY student_id;
