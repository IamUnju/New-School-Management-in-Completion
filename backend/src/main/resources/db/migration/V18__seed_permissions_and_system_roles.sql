-- =====================================================================
-- V18 — Global reference data: the permission catalogue and the system role.
-- Per-school roles (School Administrator, Head Teacher, Teacher, ...) are created by the
-- school onboarding use case, not here, because they carry a school_id.
-- Later phases add permissions with new migrations (INSERT ... ON CONFLICT DO NOTHING).
-- =====================================================================
INSERT INTO identity.permissions (permission_code, module_name, description) VALUES
  -- platform
  ('SYSTEM_ADMINISTRATION',           'platform',       'Register schools, switch between schools, manage the platform'),
  ('SYSTEM_MONITORING_VIEW',          'platform',       'View health, metrics and monitoring endpoints'),
  ('DASHBOARD_VIEW',                  'reporting',      'View the school dashboard'),
  -- portals
  ('PORTAL_TEACHER_ACCESS',           'portals',        'Use the teacher portal'),
  ('PORTAL_PARENT_ACCESS',            'portals',        'Use the parent portal'),
  ('PORTAL_STUDENT_ACCESS',           'portals',        'Use the student portal'),
  ('PORTAL_FINANCE_ACCESS',           'portals',        'Use the finance desk'),
  -- core
  ('CORE_SCHOOL_VIEW',                'core',           'View the school profile'),
  ('CORE_SCHOOL_MANAGE',              'core',           'Edit the school profile and settings'),
  ('CORE_ACADEMIC_STRUCTURE_VIEW',    'core',           'View academic years, terms, levels, streams, classes and classrooms'),
  ('CORE_ACADEMIC_STRUCTURE_MANAGE',  'core',           'Manage academic years, terms, levels, streams, classes and classrooms'),
  -- identity
  ('IDENTITY_USER_VIEW',              'identity',       'View user accounts'),
  ('IDENTITY_USER_MANAGE',            'identity',       'Create, edit, activate and deactivate user accounts'),
  ('IDENTITY_ROLE_VIEW',              'identity',       'View roles and permissions'),
  ('IDENTITY_ROLE_MANAGE',            'identity',       'Create and edit roles and their permissions'),
  -- students
  ('STUDENT_VIEW',                    'students',       'View students'),
  ('STUDENT_MANAGE',                  'students',       'Edit student records, guardians and documents'),
  ('STUDENT_ADMIT',                   'students',       'Admit and enroll students'),
  ('STUDENT_TRANSFER',                'students',       'Transfer students between classes'),
  ('STUDENT_PROMOTE',                 'students',       'Run year-end promotion'),
  ('STUDENT_IMPORT',                  'students',       'Bulk import students and guardians'),
  ('STUDENT_ATTENDANCE_TAKE',         'students',       'Take daily attendance'),
  ('STUDENT_ATTENDANCE_VIEW',         'students',       'View attendance records'),
  ('STUDENT_DISCIPLINE_MANAGE',       'students',       'Record disciplinary cases'),
  ('STUDENT_MEDICAL_VIEW',            'students',       'View medical records'),
  -- academics & timetable
  ('ACADEMICS_VIEW',                  'academics',      'View subjects, curriculum and teacher assignments'),
  ('ACADEMICS_MANAGE',                'academics',      'Manage subjects, curriculum, combinations and teacher assignments'),
  ('TIMETABLE_VIEW',                  'timetable',      'View timetables'),
  ('TIMETABLE_MANAGE',                'timetable',      'Generate and edit timetables'),
  ('TIMETABLE_PUBLISH',               'timetable',      'Publish timetables'),
  -- examinations
  ('EXAMINATION_VIEW',                'examinations',   'View examinations, assessments and results'),
  ('EXAMINATION_MANAGE',              'examinations',   'Manage grading, assessments and examinations'),
  ('EXAMINATION_MARKS_ENTER',         'examinations',   'Enter and submit marks for assigned subjects'),
  ('EXAMINATION_RESULTS_APPROVE',     'examinations',   'Approve computed results'),
  ('EXAMINATION_RESULTS_PUBLISH',     'examinations',   'Publish results to parents and students'),
  ('EXAMINATION_CLEARANCE_MANAGE',    'examinations',   'Manage examination fee clearance rules'),
  ('EXAMINATION_NUMBER_OVERRIDE',     'examinations',   'Issue examination numbers by manual override'),
  -- finance
  ('FINANCE_VIEW',                    'finance',        'View fees, invoices and balances'),
  ('FINANCE_FEE_MANAGE',              'finance',        'Manage fee categories and fee structures'),
  ('FINANCE_INVOICE_MANAGE',          'finance',        'Generate and adjust invoices'),
  ('FINANCE_DISCOUNT_MANAGE',         'finance',        'Manage discounts and scholarships'),
  ('FINANCE_PAYMENT_VIEW',            'finance',        'View payments and receipts'),
  ('FINANCE_PAYMENT_CREATE',          'finance',        'Record payments'),
  ('FINANCE_PAYMENT_REVERSE',         'finance',        'Reverse payments'),
  -- hr & payroll
  ('HR_EMPLOYEE_VIEW',                'hr',             'View employees'),
  ('HR_EMPLOYEE_MANAGE',              'hr',             'Manage employees, contracts and qualifications'),
  ('HR_LEAVE_APPROVE',                'hr',             'Approve leave requests'),
  ('HR_ATTENDANCE_MANAGE',            'hr',             'Record staff attendance'),
  ('PAYROLL_VIEW',                    'payroll',        'View payroll'),
  ('PAYROLL_MANAGE',                  'payroll',        'Prepare and calculate payroll'),
  ('PAYROLL_APPROVE',                 'payroll',        'Approve and pay payroll'),
  -- accounting
  ('ACCOUNTING_VIEW',                 'accounting',     'View accounts, journals and financial reports'),
  ('ACCOUNTING_JOURNAL_POST',         'accounting',     'Post manual journals'),
  ('ACCOUNTING_EXPENSE_REQUEST',      'accounting',     'Request expenses'),
  ('ACCOUNTING_EXPENSE_APPROVE',      'accounting',     'Approve and pay expenses'),
  ('ACCOUNTING_PERIOD_CLOSE',         'accounting',     'Open and close financial periods'),
  ('ACCOUNTING_BUDGET_MANAGE',        'accounting',     'Manage budgets'),
  -- events & communications
  ('EVENTS_VIEW',                     'events',         'View events, announcements and holidays'),
  ('EVENTS_MANAGE',                   'events',         'Manage events, announcements and holidays'),
  ('COMMUNICATIONS_SEND',             'communications', 'Send SMS and email messages'),
  ('COMMUNICATIONS_TEMPLATE_MANAGE',  'communications', 'Manage message templates'),
  -- reporting, audit, approvals
  ('REPORTING_VIEW',                  'reporting',      'View and export reports'),
  ('AUDIT_VIEW',                      'audit',          'View the audit log'),
  ('APPROVAL_WORKFLOW_MANAGE',        'audit',          'Configure approval workflows'),
  -- library & store
  ('LIBRARY_MANAGE',                  'library',        'Manage the library'),
  ('STORE_MANAGE',                    'store',          'Manage the store and inventory')
ON CONFLICT (permission_code) DO NOTHING;

-- System role (school_id NULL). Holders are Super Administrators and receive every permission.
INSERT INTO identity.roles (school_id, role_name, description)
VALUES (NULL, 'Super Administrator', 'Platform administrator: registers schools and can act in any school')
ON CONFLICT DO NOTHING;

INSERT INTO identity.role_permissions (role_id, permission_id)
SELECT r.role_id, p.permission_id
FROM identity.roles r
JOIN identity.permissions p ON p.permission_code IN ('SYSTEM_ADMINISTRATION', 'SYSTEM_MONITORING_VIEW')
WHERE r.school_id IS NULL AND r.role_name = 'Super Administrator'
ON CONFLICT DO NOTHING;
