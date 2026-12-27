-- =====================================================================
-- V20 — Phase 4: finance, examination numbers and the notification outbox.
-- Additions only; V9, V8 and V14 stay unchanged.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. school_id on finance/examination rows that are listed per school.
--    Their parent (the student) lives in another module, so the Hibernate tenant filter
--    needs the school on the row itself. Back-filled from the student.
-- ---------------------------------------------------------------------
ALTER TABLE finance.student_fee_accounts ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE finance.student_fee_accounts t SET school_id = s.school_id FROM students.students s WHERE s.student_id = t.student_id;
ALTER TABLE finance.student_fee_accounts ALTER COLUMN school_id SET NOT NULL;

ALTER TABLE finance.fee_invoices ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE finance.fee_invoices t SET school_id = s.school_id FROM students.students s WHERE s.student_id = t.student_id;
ALTER TABLE finance.fee_invoices ALTER COLUMN school_id SET NOT NULL;
CREATE INDEX ix_fee_invoices_school_status ON finance.fee_invoices (school_id, status, invoice_date);
CREATE INDEX ix_fee_invoices_student ON finance.fee_invoices (student_id, invoice_date);

ALTER TABLE finance.student_optional_fees ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE finance.student_optional_fees t SET school_id = s.school_id FROM students.students s WHERE s.student_id = t.student_id;
ALTER TABLE finance.student_optional_fees ALTER COLUMN school_id SET NOT NULL;

ALTER TABLE finance.fee_discounts ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE finance.fee_discounts t SET school_id = s.school_id FROM students.students s WHERE s.student_id = t.student_id;
ALTER TABLE finance.fee_discounts ALTER COLUMN school_id SET NOT NULL;

ALTER TABLE finance.student_scholarships ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE finance.student_scholarships t SET school_id = s.school_id FROM students.students s WHERE s.student_id = t.student_id;
ALTER TABLE finance.student_scholarships ALTER COLUMN school_id SET NOT NULL;

ALTER TABLE examinations.examination_numbers ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE examinations.examination_numbers t SET school_id = e.school_id FROM examinations.examinations e WHERE e.examination_id = t.examination_id;
ALTER TABLE examinations.examination_numbers ALTER COLUMN school_id SET NOT NULL;

CREATE INDEX ix_payments_school_date ON finance.payments (school_id, payment_date);
CREATE INDEX ix_allocations_invoice ON finance.payment_allocations (invoice_id);

-- ---------------------------------------------------------------------
-- 2. Balances stay derived; the views also expose school_id (appended, so existing columns keep their order).
-- ---------------------------------------------------------------------
CREATE OR REPLACE VIEW finance.v_invoice_balances AS
SELECT i.invoice_id,
       i.student_id,
       i.academic_year_id,
       i.term_id,
       i.due_date,
       i.total_amount,
       COALESCE(SUM(pa.allocated_amount) FILTER (WHERE p.status = 'CONFIRMED'), 0)                  AS paid_amount,
       i.total_amount - COALESCE(SUM(pa.allocated_amount) FILTER (WHERE p.status = 'CONFIRMED'), 0) AS balance,
       i.school_id
FROM finance.fee_invoices i
LEFT JOIN finance.payment_allocations pa ON pa.invoice_id = i.invoice_id
LEFT JOIN finance.payments p             ON p.payment_id = pa.payment_id
WHERE i.status <> 'CANCELLED'
GROUP BY i.invoice_id;

CREATE OR REPLACE VIEW finance.v_student_balances AS
SELECT student_id,
       SUM(total_amount) AS total_billed,
       SUM(paid_amount)  AS total_paid,
       SUM(balance)      AS total_balance,
       school_id
FROM finance.v_invoice_balances
GROUP BY student_id, school_id;

-- ---------------------------------------------------------------------
-- 3. Payment methods (global reference data) with a stable code used by gateways and webhooks.
-- ---------------------------------------------------------------------
ALTER TABLE finance.payment_methods ADD COLUMN method_code VARCHAR(30);
ALTER TABLE finance.payment_methods ADD COLUMN manual_entry BOOLEAN NOT NULL DEFAULT TRUE;
INSERT INTO finance.payment_methods (method_code, method_name, provider, manual_entry) VALUES
  ('CASH',     'Cash',          NULL,         TRUE),
  ('BANK',     'Bank deposit',  NULL,         TRUE),
  ('MPESA',    'M-Pesa',        'AGGREGATOR', TRUE),
  ('MIXX',     'Mixx by Yas',   'AGGREGATOR', TRUE),
  ('AIRTEL',   'Airtel Money',  'AGGREGATOR', TRUE),
  ('HALOPESA', 'HaloPesa',      'AGGREGATOR', TRUE),
  ('GEPG',     'GePG',          NULL,         TRUE)
ON CONFLICT (method_name) DO NOTHING;
UPDATE finance.payment_methods SET method_code = upper(regexp_replace(method_name, '[^A-Za-z]', '', 'g'))
WHERE method_code IS NULL;
ALTER TABLE finance.payment_methods ALTER COLUMN method_code SET NOT NULL;
ALTER TABLE finance.payment_methods ADD CONSTRAINT uq_payment_method_code UNIQUE (method_code);

-- ---------------------------------------------------------------------
-- 4. Payment reversals need a second person: the request waits here until approved or rejected.
--    (Phase 7 moves this onto the generic audit approval workflows.)
-- ---------------------------------------------------------------------
CREATE TABLE finance.payment_reversal_requests (
    request_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID NOT NULL REFERENCES core.schools(school_id),
    payment_id    UUID NOT NULL REFERENCES finance.payments(payment_id),
    reason        TEXT NOT NULL,
    requested_by  UUID NOT NULL REFERENCES identity.users(user_id),
    requested_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    status        VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','APPROVED','REJECTED')),
    decided_by    UUID REFERENCES identity.users(user_id),
    decided_at    TIMESTAMPTZ,
    decision_note TEXT,
    CHECK (status = 'PENDING' OR (decided_by IS NOT NULL AND decided_at IS NOT NULL))
);
CREATE UNIQUE INDEX uq_open_reversal_request ON finance.payment_reversal_requests (payment_id) WHERE status = 'PENDING';
CREATE INDEX ix_reversal_requests_school ON finance.payment_reversal_requests (school_id, status);

-- ---------------------------------------------------------------------
-- 5. Examination numbers: a reversal never deletes a number, it flags it for Head Teacher review.
-- ---------------------------------------------------------------------
ALTER TABLE examinations.examination_numbers
    ADD COLUMN review_required BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN review_reason   TEXT,
    ADD COLUMN grade_level_id  UUID REFERENCES core.grade_levels(grade_level_id);
CREATE INDEX ix_examination_numbers_review ON examinations.examination_numbers (school_id, review_required)
    WHERE review_required;

-- ---------------------------------------------------------------------
-- 6. Notification outbox: retries with backoff, idempotent sources, readable recipients.
-- ---------------------------------------------------------------------
ALTER TABLE communications.notifications
    ADD COLUMN source_id     UUID,
    ADD COLUMN channel       VARCHAR(20) NOT NULL DEFAULT 'SMS',
    ADD COLUMN language_code VARCHAR(5)  NOT NULL DEFAULT 'sw';
CREATE UNIQUE INDEX uq_notification_source ON communications.notifications (school_id, notification_type, source_id)
    WHERE source_id IS NOT NULL;
CREATE INDEX ix_notifications_school_time ON communications.notifications (school_id, created_at);

ALTER TABLE communications.notification_recipients
    ADD COLUMN recipient_name  VARCHAR(150),
    ADD COLUMN next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN last_error      TEXT,
    ADD COLUMN sent_at         TIMESTAMPTZ;
CREATE INDEX ix_recipients_due ON communications.notification_recipients (next_attempt_at) WHERE delivery_status = 'QUEUED';

-- System default templates (school_id NULL); a school may add its own version with the same name.
INSERT INTO communications.notification_templates (school_id, template_name, channel, language_code, subject, message_body) VALUES
  (NULL, 'INVOICE_ISSUED', 'SMS', 'sw', 'Ankara ya ada',
   '{{school_name}}: Ankara {{invoice_number}} ya {{student_name}} ni {{currency}} {{amount}}, mwisho {{due_date}}. Lipa kwa namba ya malipo {{control_number}}.'),
  (NULL, 'INVOICE_ISSUED', 'SMS', 'en', 'Fee invoice',
   '{{school_name}}: Invoice {{invoice_number}} for {{student_name}} is {{currency}} {{amount}}, due {{due_date}}. Pay with control number {{control_number}}.'),
  (NULL, 'PAYMENT_RECEIVED', 'SMS', 'sw', 'Malipo yamepokelewa',
   '{{school_name}}: Tumepokea {{currency}} {{amount}} kwa {{student_name}}. Risiti {{receipt_number}}. Salio: {{currency}} {{balance}}.'),
  (NULL, 'PAYMENT_RECEIVED', 'SMS', 'en', 'Payment received',
   '{{school_name}}: We received {{currency}} {{amount}} for {{student_name}}. Receipt {{receipt_number}}. Balance: {{currency}} {{balance}}.'),
  (NULL, 'EXAM_NUMBER_ISSUED', 'SMS', 'sw', 'Namba ya mtihani',
   '{{school_name}}: {{student_name}} amepata namba ya mtihani {{examination_number}} kwa {{examination_name}}.'),
  (NULL, 'EXAM_NUMBER_ISSUED', 'SMS', 'en', 'Examination number',
   '{{school_name}}: {{student_name}} has been issued examination number {{examination_number}} for {{examination_name}}.')
ON CONFLICT DO NOTHING;
