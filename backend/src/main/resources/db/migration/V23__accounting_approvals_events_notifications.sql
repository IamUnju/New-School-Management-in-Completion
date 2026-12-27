-- =====================================================================
-- V23 — Phase 7: approval workflows, double-entry accounting, events, all automatic notifications.
-- Additions only; V12–V15 stay unchanged.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. Approval workflows (audit).
-- ---------------------------------------------------------------------
ALTER TABLE audit.approval_workflows
    ADD COLUMN description         VARCHAR(255),
    ADD COLUMN allow_self_approval BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN is_active           BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE audit.approval_requests ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE audit.approval_requests r SET school_id = w.school_id FROM audit.approval_workflows w WHERE w.workflow_id = r.workflow_id;
ALTER TABLE audit.approval_requests ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE audit.approval_requests
    ADD COLUMN summary     VARCHAR(500),
    ADD COLUMN amount      NUMERIC(14,2),
    ADD COLUMN decided_at  TIMESTAMPTZ,
    ADD COLUMN decided_by  UUID REFERENCES identity.users(user_id);
CREATE INDEX ix_approval_requests_school ON audit.approval_requests (school_id, status, created_at);

-- ---------------------------------------------------------------------
-- 2. Accounting.
-- ---------------------------------------------------------------------
ALTER TABLE accounting.chart_of_accounts
    ADD COLUMN description VARCHAR(255),
    ADD COLUMN is_system   BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE accounting.financial_periods
    ADD COLUMN closed_at TIMESTAMPTZ,
    ADD COLUMN closed_by UUID REFERENCES identity.users(user_id);
ALTER TABLE accounting.financial_periods ADD CONSTRAINT financial_periods_dates_check CHECK (end_date >= start_date);

ALTER TABLE accounting.journal_entries
    ADD COLUMN created_by  UUID REFERENCES identity.users(user_id),
    ADD COLUMN created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN reversal_of UUID REFERENCES accounting.journal_entries(journal_id);
CREATE INDEX ix_journal_school_date ON accounting.journal_entries (school_id, transaction_date);
CREATE UNIQUE INDEX uq_journal_reversal ON accounting.journal_entries (reversal_of) WHERE reversal_of IS NOT NULL;

ALTER TABLE accounting.journal_entry_lines
    ADD COLUMN description VARCHAR(255),
    ADD COLUMN line_order  SMALLINT NOT NULL DEFAULT 0;
CREATE INDEX ix_journal_lines_account ON accounting.journal_entry_lines (account_id);

ALTER TABLE accounting.income_records
    ADD COLUMN received_into VARCHAR(10) NOT NULL DEFAULT 'CASH' CHECK (received_into IN ('CASH','BANK','MOBILE')),
    ADD COLUMN reference     VARCHAR(100),
    ADD COLUMN created_by    UUID REFERENCES identity.users(user_id),
    ADD COLUMN created_at    TIMESTAMPTZ NOT NULL DEFAULT now();

ALTER TABLE accounting.expense_requests
    ADD COLUMN category_id   UUID REFERENCES accounting.expense_categories(category_id),
    ADD COLUMN needed_by     DATE,
    ADD COLUMN decided_by    UUID REFERENCES identity.users(user_id),
    ADD COLUMN decided_at    TIMESTAMPTZ,
    ADD COLUMN decision_note TEXT;
ALTER TABLE accounting.expense_requests DROP CONSTRAINT IF EXISTS expense_requests_approval_status_check;
ALTER TABLE accounting.expense_requests ADD CONSTRAINT expense_requests_approval_status_check
    CHECK (approval_status IN ('PENDING','APPROVED','REJECTED','CANCELLED'));

ALTER TABLE accounting.expense_records
    ADD COLUMN supplier   VARCHAR(150),
    ADD COLUMN created_by UUID REFERENCES identity.users(user_id),
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now();
CREATE UNIQUE INDEX uq_expense_record_request ON accounting.expense_records (request_id) WHERE request_id IS NOT NULL;

ALTER TABLE accounting.expense_payments ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE accounting.expense_payments p SET school_id = e.school_id FROM accounting.expense_records e WHERE e.expense_id = p.expense_id;
ALTER TABLE accounting.expense_payments ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE accounting.expense_payments
    ADD COLUMN paid_from  VARCHAR(10) NOT NULL DEFAULT 'BANK' CHECK (paid_from IN ('CASH','BANK','MOBILE')),
    ADD COLUMN journal_id UUID REFERENCES accounting.journal_entries(journal_id),
    ADD COLUMN created_by UUID REFERENCES identity.users(user_id),
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now();

ALTER TABLE accounting.budgets
    ADD COLUMN approved_by UUID REFERENCES identity.users(user_id),
    ADD COLUMN approved_at TIMESTAMPTZ,
    ADD COLUMN created_at  TIMESTAMPTZ NOT NULL DEFAULT now();
CREATE UNIQUE INDEX uq_budget_approved_year ON accounting.budgets (school_id, academic_year_id) WHERE status = 'APPROVED';
ALTER TABLE accounting.budget_items ADD COLUMN notes VARCHAR(255);

-- ---------------------------------------------------------------------
-- 3. Events and announcements.
-- ---------------------------------------------------------------------
ALTER TABLE events.school_events
    ADD COLUMN all_day    BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN status     VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED' CHECK (status IN ('SCHEDULED','CANCELLED')),
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now();
ALTER TABLE events.school_events ADD CONSTRAINT school_events_dates_check
    CHECK (end_datetime IS NULL OR end_datetime >= start_datetime);

ALTER TABLE events.announcements
    ADD COLUMN send_sms   BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now();
CREATE INDEX ix_announcements_school ON events.announcements (school_id, published_at);
CREATE INDEX ix_holidays_school ON events.school_holidays (school_id, start_date);

-- ---------------------------------------------------------------------
-- 4. Notification templates for the remaining automatic messages.
-- ---------------------------------------------------------------------
INSERT INTO communications.notification_templates (school_id, template_name, channel, language_code, subject, message_body) VALUES
  (NULL, 'FEE_REMINDER', 'SMS', 'sw', 'Kumbusho la ada',
   '{{school_name}}: Ada ya {{student_name}} ya {{currency}} {{balance}} (ankara {{invoice_number}}) inatakiwa kulipwa {{due_date}}. Namba ya malipo {{control_number}}.'),
  (NULL, 'FEE_REMINDER', 'SMS', 'en', 'Fee reminder',
   '{{school_name}}: {{currency}} {{balance}} for {{student_name}} (invoice {{invoice_number}}) is due on {{due_date}}. Control number {{control_number}}.'),
  (NULL, 'FEE_OVERDUE', 'SMS', 'sw', 'Ada imechelewa',
   '{{school_name}}: Ada ya {{student_name}} ya {{currency}} {{balance}} (ankara {{invoice_number}}) imepita tarehe {{due_date}} kwa siku {{days_overdue}}. Tafadhali lipa kwa namba {{control_number}}.'),
  (NULL, 'FEE_OVERDUE', 'SMS', 'en', 'Fees overdue',
   '{{school_name}}: {{currency}} {{balance}} for {{student_name}} (invoice {{invoice_number}}) is {{days_overdue}} days overdue since {{due_date}}. Please pay with control number {{control_number}}.'),
  (NULL, 'STUDENT_ABSENT', 'SMS', 'sw', 'Mahudhurio',
   '{{school_name}}: {{student_name}} hakuhudhuria shule leo {{date}}. Tafadhali wasiliana na shule.'),
  (NULL, 'STUDENT_ABSENT', 'SMS', 'en', 'Attendance',
   '{{school_name}}: {{student_name}} was absent from school today, {{date}}. Please contact the school.'),
  (NULL, 'EXAM_SCHEDULE', 'SMS', 'sw', 'Ratiba ya mtihani',
   '{{school_name}}: Kesho {{date}} mtihani wa {{subject_name}} ({{examination_name}}) kwa {{class_name}} saa {{start_time}}.'),
  (NULL, 'EXAM_SCHEDULE', 'SMS', 'en', 'Examination schedule',
   '{{school_name}}: Tomorrow {{date}}, {{subject_name}} ({{examination_name}}) for {{class_name}} at {{start_time}}.'),
  (NULL, 'EVENT_ANNOUNCED', 'SMS', 'sw', 'Tukio',
   '{{school_name}}: {{title}} tarehe {{date}}{{location_text}}. {{description}}'),
  (NULL, 'EVENT_ANNOUNCED', 'SMS', 'en', 'Event',
   '{{school_name}}: {{title}} on {{date}}{{location_text}}. {{description}}'),
  (NULL, 'EVENT_REMINDER', 'SMS', 'sw', 'Kumbusho la tukio',
   '{{school_name}}: Kumbusho - {{title}} kesho {{date}}{{location_text}}.'),
  (NULL, 'EVENT_REMINDER', 'SMS', 'en', 'Event reminder',
   '{{school_name}}: Reminder - {{title}} tomorrow, {{date}}{{location_text}}.'),
  (NULL, 'ANNOUNCEMENT', 'SMS', 'sw', 'Tangazo', '{{school_name}}: {{title}} - {{content}}'),
  (NULL, 'ANNOUNCEMENT', 'SMS', 'en', 'Announcement', '{{school_name}}: {{title}} - {{content}}'),
  (NULL, 'BULK', 'SMS', 'sw', 'Ujumbe', '{{school_name}}: {{message}}'),
  (NULL, 'BULK', 'SMS', 'en', 'Message', '{{school_name}}: {{message}}')
ON CONFLICT DO NOTHING;
