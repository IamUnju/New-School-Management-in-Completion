-- =====================================================================
-- Phase 8: read-only reporting views for dashboards.
-- The reporting module owns no tables. It reads other modules ONLY through these views, and every query on them
-- filters by school_id explicitly (JdbcTemplate is not covered by the Hibernate tenant filter).
-- Balances stay derived: fee figures come from finance.v_invoice_balances, never from stored totals.
-- =====================================================================

CREATE SCHEMA IF NOT EXISTS reporting;

-- ---------------------------------------------------------------------
-- Students: one row per enrollment with its class, grade level and education level.
-- ---------------------------------------------------------------------
CREATE VIEW reporting.v_enrollments AS
SELECT e.enrollment_id,
       c.school_id,
       e.student_id,
       e.academic_year_id,
       e.class_id,
       c.class_name,
       gl.grade_level_id,
       gl.grade_name,
       gl.sequence_number AS grade_sequence,
       el.level_id,
       el.level_name,
       el.sequence_number AS level_sequence,
       e.is_boarder,
       e.status           AS enrollment_status,
       s.gender,
       s.status           AS student_status
FROM students.student_enrollments e
JOIN students.students s        ON s.student_id = e.student_id
JOIN core.classes c             ON c.class_id = e.class_id
JOIN core.grade_levels gl       ON gl.grade_level_id = c.grade_level_id
JOIN core.education_levels el   ON el.level_id = gl.level_id;

-- Daily attendance counts per class (EXCUSED counts neither as present nor absent).
CREATE VIEW reporting.v_student_attendance_daily AS
SELECT c.school_id,
       a.attendance_date,
       a.class_id,
       COUNT(*)                                       AS marked,
       COUNT(*) FILTER (WHERE a.status = 'PRESENT')   AS present,
       COUNT(*) FILTER (WHERE a.status = 'LATE')      AS late,
       COUNT(*) FILTER (WHERE a.status = 'ABSENT')    AS absent,
       COUNT(*) FILTER (WHERE a.status = 'EXCUSED')   AS excused
FROM students.student_attendance a
JOIN core.classes c ON c.class_id = a.class_id
GROUP BY c.school_id, a.attendance_date, a.class_id;

CREATE INDEX IF NOT EXISTS ix_student_attendance_date ON students.student_attendance (attendance_date, class_id);

-- ---------------------------------------------------------------------
-- Fees: payments by day (school time zone) and method; invoice balances with the grade level of the year.
-- ---------------------------------------------------------------------
CREATE VIEW reporting.v_payments AS
SELECT p.school_id,
       p.payment_id,
       p.student_id,
       (p.payment_date AT TIME ZONE 'Africa/Dar_es_Salaam')::date AS payment_day,
       p.amount,
       p.status,
       m.method_code,
       m.method_name
FROM finance.payments p
JOIN finance.payment_methods m ON m.payment_method_id = p.payment_method_id;

CREATE VIEW reporting.v_invoice_balances AS
SELECT b.school_id,
       b.invoice_id,
       b.student_id,
       b.academic_year_id,
       b.term_id,
       b.due_date,
       b.total_amount,
       b.paid_amount,
       b.balance,
       en.grade_level_id,
       en.grade_name,
       en.grade_sequence
FROM finance.v_invoice_balances b
LEFT JOIN reporting.v_enrollments en
       ON en.student_id = b.student_id AND en.academic_year_id = b.academic_year_id;

-- ---------------------------------------------------------------------
-- Results: report cards with their examination (class averages of the latest published examination).
-- ---------------------------------------------------------------------
CREATE VIEW reporting.v_report_cards AS
SELECT r.school_id,
       r.report_card_id,
       r.student_id,
       r.examination_id,
       x.examination_name,
       x.academic_year_id,
       x.term_id,
       r.class_id,
       c.class_name,
       gl.sequence_number AS grade_sequence,
       r.overall_average,
       r.division,
       r.status,
       r.published_at
FROM examinations.report_cards r
JOIN examinations.examinations x ON x.examination_id = r.examination_id
LEFT JOIN core.classes c         ON c.class_id = r.class_id
LEFT JOIN core.grade_levels gl   ON gl.grade_level_id = c.grade_level_id;

-- ---------------------------------------------------------------------
-- Staff: employees with department and teacher flag, attendance, leave, contracts and payroll totals.
-- ---------------------------------------------------------------------
CREATE VIEW reporting.v_staff AS
SELECT e.school_id,
       e.employee_id,
       concat_ws(' ', e.first_name, e.middle_name, e.last_name) AS full_name,
       e.gender,
       d.department_name,
       e.employment_status,
       (tp.teacher_profile_id IS NOT NULL)                       AS is_teacher
FROM hr.employees e
LEFT JOIN hr.departments d       ON d.department_id = e.department_id
LEFT JOIN hr.teacher_profiles tp ON tp.employee_id = e.employee_id;

CREATE VIEW reporting.v_staff_attendance AS
SELECT a.school_id, a.employee_id, a.attendance_date, a.status
FROM hr.employee_attendance a;

CREATE VIEW reporting.v_leave_requests AS
SELECT r.school_id, r.leave_request_id, r.employee_id, r.start_date, r.end_date, r.approval_status, r.days
FROM hr.employee_leave_requests r;

CREATE VIEW reporting.v_contracts AS
SELECT e.school_id,
       c.contract_id,
       c.employee_id,
       concat_ws(' ', e.first_name, e.middle_name, e.last_name) AS full_name,
       c.contract_type,
       c.start_date,
       c.end_date,
       c.status
FROM hr.employee_contracts c
JOIN hr.employees e ON e.employee_id = c.employee_id;

CREATE VIEW reporting.v_payroll_runs AS
SELECT r.school_id,
       r.payroll_run_id,
       p.period_name,
       p.start_date,
       r.status,
       COUNT(pr.payroll_record_id)               AS employees,
       COALESCE(SUM(pr.gross_salary), 0)         AS gross,
       COALESCE(SUM(pr.total_deductions), 0)     AS deductions,
       COALESCE(SUM(pr.net_salary), 0)           AS net,
       COALESCE(SUM(pr.employer_contributions), 0) AS employer_contributions
FROM payroll.payroll_runs r
JOIN payroll.payroll_periods p      ON p.period_id = r.period_id
LEFT JOIN payroll.payroll_records pr ON pr.payroll_run_id = r.payroll_run_id
GROUP BY r.school_id, r.payroll_run_id, p.period_name, p.start_date, r.status;

-- ---------------------------------------------------------------------
-- Spending: paid expenses by day (cash going out, for the accountant's dashboard).
-- ---------------------------------------------------------------------
CREATE VIEW reporting.v_expense_payments AS
SELECT p.school_id, p.payment_id, p.payment_date, p.amount, p.paid_from
FROM accounting.expense_payments p;
