-- =====================================================================
-- Phase 9: indexes for the lookups the application actually runs.
-- Chosen from the foreign keys without a supporting index (parent → children navigation, tenant-filtered lists,
-- portal ownership checks, outbox and ledger reads). Columns that only record who did something (created_by,
-- approved_by, ...) are left unindexed: nothing searches by them and users are never deleted.
-- =====================================================================

-- ---- core / identity
CREATE INDEX IF NOT EXISTS ix_classes_school ON core.classes (school_id, academic_year_id);
CREATE INDEX IF NOT EXISTS ix_classes_grade_level ON core.classes (grade_level_id);
CREATE INDEX IF NOT EXISTS ix_classes_class_teacher ON core.classes (class_teacher_id);
CREATE INDEX IF NOT EXISTS ix_users_school ON identity.users (school_id);
CREATE INDEX IF NOT EXISTS ix_user_sessions_user ON identity.user_sessions (user_id);
CREATE INDEX IF NOT EXISTS ix_user_roles_role ON identity.user_roles (role_id);
CREATE INDEX IF NOT EXISTS ix_role_permissions_permission ON identity.role_permissions (permission_id);

-- ---- students (portal ownership: guardian login → links → students)
CREATE INDEX IF NOT EXISTS ix_guardians_user ON students.guardians (user_id) WHERE user_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS ix_student_guardians_guardian ON students.student_guardians (guardian_id);
CREATE INDEX IF NOT EXISTS ix_enrollments_year_class ON students.student_enrollments (academic_year_id, class_id, status);
CREATE INDEX IF NOT EXISTS ix_student_addresses_student ON students.student_addresses (student_id);
CREATE INDEX IF NOT EXISTS ix_student_documents_student ON students.student_documents (student_id);
CREATE INDEX IF NOT EXISTS ix_student_medical_student ON students.student_medical_records (student_id);
CREATE INDEX IF NOT EXISTS ix_student_discipline_student ON students.student_disciplinary_records (student_id);
CREATE INDEX IF NOT EXISTS ix_student_transfers_student ON students.student_transfers (student_id);

-- ---- academics
CREATE INDEX IF NOT EXISTS ix_class_subjects_year ON academics.class_subjects (academic_year_id);
CREATE INDEX IF NOT EXISTS ix_teacher_assignments_employee ON academics.teacher_assignments (employee_id);
CREATE INDEX IF NOT EXISTS ix_teacher_assignments_year ON academics.teacher_assignments (academic_year_id, term_id);
CREATE INDEX IF NOT EXISTS ix_curriculum_subjects_grade ON academics.curriculum_subjects (grade_level_id);
CREATE INDEX IF NOT EXISTS ix_subject_selections_class_subject ON academics.student_subject_selections (class_subject_id);

-- ---- examinations
CREATE INDEX IF NOT EXISTS ix_examinations_school_year ON examinations.examinations (school_id, academic_year_id, term_id);
CREATE INDEX IF NOT EXISTS ix_examination_numbers_student ON examinations.examination_numbers (student_id);
CREATE INDEX IF NOT EXISTS ix_assessments_class_subject ON examinations.assessments (class_subject_id);
CREATE INDEX IF NOT EXISTS ix_report_cards_school_class ON examinations.report_cards (school_id, class_id);
CREATE INDEX IF NOT EXISTS ix_report_cards_student_status ON examinations.report_cards (student_id, status);
CREATE INDEX IF NOT EXISTS ix_student_results_school ON examinations.student_results (school_id);
CREATE INDEX IF NOT EXISTS ix_result_approvals_result ON examinations.result_approvals (result_id);

-- ---- finance (statements, invoicing runs, discounts)
CREATE INDEX IF NOT EXISTS ix_fee_invoices_account ON finance.fee_invoices (account_id);
CREATE INDEX IF NOT EXISTS ix_fee_invoices_year_term ON finance.fee_invoices (academic_year_id, term_id);
CREATE INDEX IF NOT EXISTS ix_fee_invoice_items_invoice ON finance.fee_invoice_items (invoice_id);
CREATE INDEX IF NOT EXISTS ix_fee_structures_school_grade ON finance.fee_structures (school_id, grade_level_id);
CREATE INDEX IF NOT EXISTS ix_fee_discounts_student ON finance.fee_discounts (student_id);
CREATE INDEX IF NOT EXISTS ix_student_scholarships_student ON finance.student_scholarships (student_id);
CREATE INDEX IF NOT EXISTS ix_student_fee_accounts_school ON finance.student_fee_accounts (school_id);

-- ---- accounting (every report reads journal lines by journal)
CREATE INDEX IF NOT EXISTS ix_journal_lines_journal ON accounting.journal_entry_lines (journal_id);
CREATE INDEX IF NOT EXISTS ix_journal_entries_period ON accounting.journal_entries (period_id);
CREATE INDEX IF NOT EXISTS ix_expense_requests_school_status ON accounting.expense_requests (school_id, approval_status);
CREATE INDEX IF NOT EXISTS ix_expense_records_school ON accounting.expense_records (school_id);
CREATE INDEX IF NOT EXISTS ix_expense_payments_expense ON accounting.expense_payments (expense_id);
CREATE INDEX IF NOT EXISTS ix_expense_payments_school_date ON accounting.expense_payments (school_id, payment_date);
CREATE INDEX IF NOT EXISTS ix_income_records_school ON accounting.income_records (school_id);

-- ---- audit, communications, events
CREATE INDEX IF NOT EXISTS ix_record_changes_log ON audit.record_changes (log_id);
CREATE INDEX IF NOT EXISTS ix_approval_actions_request ON audit.approval_actions (request_id);
CREATE INDEX IF NOT EXISTS ix_notification_recipients_notification ON communications.notification_recipients (notification_id);
CREATE INDEX IF NOT EXISTS ix_notification_recipients_user ON communications.notification_recipients (user_id);
CREATE INDEX IF NOT EXISTS ix_notification_logs_recipient ON communications.notification_logs (recipient_id);
CREATE INDEX IF NOT EXISTS ix_event_audiences_event ON events.event_audiences (event_id);
CREATE INDEX IF NOT EXISTS ix_announcement_audiences_announcement ON events.announcement_audiences (announcement_id);
CREATE INDEX IF NOT EXISTS ix_event_participants_user ON events.event_participants (user_id);

-- ---- hr / payroll
CREATE INDEX IF NOT EXISTS ix_employees_department ON hr.employees (department_id);
CREATE INDEX IF NOT EXISTS ix_employee_documents_employee ON hr.employee_documents (employee_id);
CREATE INDEX IF NOT EXISTS ix_employee_qualifications_employee ON hr.employee_qualifications (employee_id);
CREATE INDEX IF NOT EXISTS ix_payroll_runs_school ON payroll.payroll_runs (school_id);
CREATE INDEX IF NOT EXISTS ix_payroll_records_school ON payroll.payroll_records (school_id);
CREATE INDEX IF NOT EXISTS ix_salary_assignments_school ON payroll.employee_salary_assignments (school_id);
CREATE INDEX IF NOT EXISTS ix_employee_components_school ON payroll.employee_components (school_id);

-- ---- timetable (teacher's and class's own views)
CREATE INDEX IF NOT EXISTS ix_timetable_entries_teacher ON timetable.timetable_entries (teacher_id);
CREATE INDEX IF NOT EXISTS ix_timetable_entries_class ON timetable.timetable_entries (class_id);
CREATE INDEX IF NOT EXISTS ix_timetable_versions_year_term ON timetable.timetable_versions (academic_year_id, term_id);
