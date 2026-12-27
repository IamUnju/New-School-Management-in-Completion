-- =====================================================================
-- V16 — Human-readable number sequences (per school, per type, per scope)
-- Used by NumberSequenceService for admission, employee, invoice, receipt,
-- examination and journal reference numbers. Rows are locked with
-- SELECT ... FOR UPDATE (via INSERT ... ON CONFLICT DO UPDATE) so concurrent
-- requests never receive the same value.
-- =====================================================================
CREATE TABLE core.number_sequences (
    sequence_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id      UUID NOT NULL REFERENCES core.schools(school_id),
    sequence_type  VARCHAR(50)  NOT NULL,          -- ADMISSION, EMPLOYEE, INVOICE, RECEIPT, EXAMINATION, JOURNAL, ...
    scope_key      VARCHAR(100) NOT NULL DEFAULT '', -- e.g. '2027' or '<examination_id>'; '' = no scope
    current_value  BIGINT NOT NULL DEFAULT 0 CHECK (current_value >= 0),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (school_id, sequence_type, scope_key)
);
