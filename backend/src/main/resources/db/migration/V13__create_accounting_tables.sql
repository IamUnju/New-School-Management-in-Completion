-- =====================================================================
-- 12. ACCOUNTING — double entry
-- =====================================================================
CREATE TABLE accounting.chart_of_accounts (
    account_id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id         UUID NOT NULL REFERENCES core.schools(school_id),
    account_code      VARCHAR(20)  NOT NULL,
    account_name      VARCHAR(150) NOT NULL,
    account_type      VARCHAR(20)  NOT NULL CHECK (account_type IN ('ASSET','LIABILITY','EQUITY','INCOME','EXPENSE')),
    parent_account_id UUID REFERENCES accounting.chart_of_accounts(account_id),
    is_active         BOOLEAN NOT NULL DEFAULT TRUE,  -- ADDED
    UNIQUE (school_id, account_code)
);

CREATE TABLE accounting.financial_periods (
    period_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id   UUID NOT NULL REFERENCES core.schools(school_id),
    period_name VARCHAR(50) NOT NULL,
    start_date  DATE NOT NULL,
    end_date    DATE NOT NULL,
    status      VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','CLOSED')),
    UNIQUE (school_id, start_date)
);

CREATE TABLE accounting.income_categories (
    category_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID NOT NULL REFERENCES core.schools(school_id),
    category_name VARCHAR(100) NOT NULL,
    account_id    UUID REFERENCES accounting.chart_of_accounts(account_id),  -- ADDED: where it posts
    UNIQUE (school_id, category_name)
);

CREATE TABLE accounting.expense_categories (
    category_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID NOT NULL REFERENCES core.schools(school_id),
    category_name VARCHAR(100) NOT NULL,
    account_id    UUID REFERENCES accounting.chart_of_accounts(account_id),  -- ADDED: where it posts
    UNIQUE (school_id, category_name)
);

CREATE TABLE accounting.journal_entries (
    journal_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    period_id        UUID NOT NULL REFERENCES accounting.financial_periods(period_id),
    reference_number VARCHAR(50) NOT NULL,
    transaction_date DATE NOT NULL,
    description      TEXT,
    source_module    VARCHAR(30),                    -- ADDED: FINANCE, PAYROLL, ACCOUNTING, MANUAL
    source_id        UUID,                           -- ADDED: payment_id, payroll_run_id, expense_id ...
    status           VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','POSTED','REVERSED')),
    posted_at        TIMESTAMPTZ,                    -- ADDED
    UNIQUE (school_id, reference_number)
);
-- one posting per source document: prevents duplicate financial records
CREATE UNIQUE INDEX uq_journal_source ON accounting.journal_entries (source_module, source_id)
    WHERE source_id IS NOT NULL AND status <> 'REVERSED';

CREATE TABLE accounting.journal_entry_lines (
    line_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    journal_id    UUID NOT NULL REFERENCES accounting.journal_entries(journal_id) ON DELETE CASCADE,
    account_id    UUID NOT NULL REFERENCES accounting.chart_of_accounts(account_id),
    debit_amount  NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (debit_amount >= 0),
    credit_amount NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (credit_amount >= 0),
    CHECK ((debit_amount > 0) <> (credit_amount > 0))   -- each line is either a debit or a credit
);

CREATE TABLE accounting.income_records (
    income_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id   UUID NOT NULL REFERENCES core.schools(school_id),
    category_id UUID NOT NULL REFERENCES accounting.income_categories(category_id),
    amount      NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    income_date DATE NOT NULL,
    description TEXT,
    journal_id  UUID REFERENCES accounting.journal_entries(journal_id)   -- ADDED: its posting
);

CREATE TABLE accounting.expense_requests (
    request_id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id       UUID NOT NULL REFERENCES core.schools(school_id),
    requested_by    UUID NOT NULL REFERENCES identity.users(user_id),
    amount          NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    purpose         TEXT NOT NULL,
    approval_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (approval_status IN ('PENDING','APPROVED','REJECTED')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE accounting.expense_records (
    expense_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id    UUID NOT NULL REFERENCES core.schools(school_id),
    category_id  UUID NOT NULL REFERENCES accounting.expense_categories(category_id),
    request_id   UUID REFERENCES accounting.expense_requests(request_id),
    amount       NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    expense_date DATE NOT NULL,
    description  TEXT,
    receipt_url  TEXT,                               -- ADDED
    journal_id   UUID REFERENCES accounting.journal_entries(journal_id)  -- ADDED
);

CREATE TABLE accounting.expense_payments (
    payment_id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    expense_id        UUID NOT NULL REFERENCES accounting.expense_records(expense_id),
    amount            NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    payment_date      DATE NOT NULL,
    payment_reference VARCHAR(100)
);

CREATE TABLE accounting.budgets (
    budget_id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    academic_year_id UUID NOT NULL REFERENCES core.academic_years(academic_year_id),
    budget_name      VARCHAR(150) NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','APPROVED','CLOSED'))
);

CREATE TABLE accounting.budget_items (
    budget_item_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    budget_id        UUID NOT NULL REFERENCES accounting.budgets(budget_id) ON DELETE CASCADE,
    account_id       UUID NOT NULL REFERENCES accounting.chart_of_accounts(account_id),
    allocated_amount NUMERIC(14,2) NOT NULL CHECK (allocated_amount >= 0),
    UNIQUE (budget_id, account_id)
);

-- Rule: a POSTED journal must balance (total debits = total credits) and be non-empty.
CREATE FUNCTION accounting.check_journal_balanced() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    v_debits  NUMERIC(14,2);
    v_credits NUMERIC(14,2);
BEGIN
    IF NEW.status = 'POSTED' THEN
        SELECT COALESCE(SUM(debit_amount),0), COALESCE(SUM(credit_amount),0)
          INTO v_debits, v_credits
          FROM accounting.journal_entry_lines WHERE journal_id = NEW.journal_id;
        IF v_debits = 0 OR v_debits <> v_credits THEN
            RAISE EXCEPTION 'Journal % is not balanced (debits %, credits %)', NEW.reference_number, v_debits, v_credits;
        END IF;
    END IF;
    RETURN NEW;
END $$;

CREATE CONSTRAINT TRIGGER trg_journal_balanced
    AFTER INSERT OR UPDATE OF status ON accounting.journal_entries
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION accounting.check_journal_balanced();

-- Rule: lines of a POSTED journal cannot be changed (reverse with a new journal instead).
CREATE FUNCTION accounting.block_posted_line_changes() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE v_status VARCHAR(20);
BEGIN
    SELECT status INTO v_status FROM accounting.journal_entries
     WHERE journal_id = COALESCE(NEW.journal_id, OLD.journal_id);
    IF v_status = 'POSTED' THEN
        RAISE EXCEPTION 'Cannot modify lines of a posted journal; create a reversing entry';
    END IF;
    RETURN COALESCE(NEW, OLD);
END $$;

CREATE TRIGGER trg_block_posted_lines
    BEFORE UPDATE OR DELETE ON accounting.journal_entry_lines
    FOR EACH ROW EXECUTE FUNCTION accounting.block_posted_line_changes();
