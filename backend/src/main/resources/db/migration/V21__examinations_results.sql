-- =====================================================================
-- V21 — Phase 5: grading, assessments, marks, results and report cards.
-- Additions only; V8 stays unchanged.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. Grading: one active grading system per education level of a school.
-- ---------------------------------------------------------------------
CREATE UNIQUE INDEX uq_grading_system_active_level ON examinations.grading_systems (school_id, level_id) WHERE is_active;

-- ---------------------------------------------------------------------
-- 2. Assessments (assignments, tests, main-examination papers).
--    school_id for the tenant filter; created_by becomes optional because administrators
--    without an employee record may also create assessments (created_by_user is always set).
-- ---------------------------------------------------------------------
ALTER TABLE examinations.assessments ADD COLUMN school_id UUID REFERENCES core.schools(school_id);
UPDATE examinations.assessments a SET school_id = y.school_id
FROM core.academic_terms t JOIN core.academic_years y ON y.academic_year_id = t.academic_year_id
WHERE t.term_id = a.term_id;
ALTER TABLE examinations.assessments ALTER COLUMN school_id SET NOT NULL;
ALTER TABLE examinations.assessments ALTER COLUMN created_by DROP NOT NULL;
ALTER TABLE examinations.assessments
    ADD COLUMN created_by_user        UUID REFERENCES identity.users(user_id),
    ADD COLUMN attachment_name        VARCHAR(255),
    ADD COLUMN accepts_submissions    BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN marks_submitted_at     TIMESTAMPTZ,
    ADD COLUMN marks_submitted_by     UUID REFERENCES identity.users(user_id);
CREATE INDEX ix_assessments_school_term ON examinations.assessments (school_id, term_id);
CREATE INDEX ix_assessments_examination ON examinations.assessments (examination_id) WHERE examination_id IS NOT NULL;
-- one paper per class subject per examination
CREATE UNIQUE INDEX uq_assessment_exam_paper ON examinations.assessments (examination_id, class_subject_id)
    WHERE examination_id IS NOT NULL;

ALTER TABLE examinations.student_assessments
    ADD COLUMN entered_by_user      UUID REFERENCES identity.users(user_id),
    ADD COLUMN submission_name      VARCHAR(255),
    ADD COLUMN turned_in_at         TIMESTAMPTZ,
    ADD COLUMN updated_at           TIMESTAMPTZ NOT NULL DEFAULT now();

-- ---------------------------------------------------------------------
-- 3. Examination subjects and schedules: one sitting of a subject per class.
-- ---------------------------------------------------------------------
CREATE UNIQUE INDEX uq_examination_schedule ON examinations.examination_schedules (examination_subject_id, class_id);
CREATE INDEX ix_examination_schedules_class ON examinations.examination_schedules (class_id, examination_date);

-- ---------------------------------------------------------------------
-- 4. Results: school, class and grade level at the time of computation (positions are per class and grade level).
-- ---------------------------------------------------------------------
ALTER TABLE examinations.student_results
    ADD COLUMN school_id         UUID REFERENCES core.schools(school_id),
    ADD COLUMN class_id          UUID REFERENCES core.classes(class_id),
    ADD COLUMN grade_level_id    UUID REFERENCES core.grade_levels(grade_level_id),
    ADD COLUMN assessments_count SMALLINT,
    ADD COLUMN teacher_comment   TEXT,
    ADD COLUMN computed_at       TIMESTAMPTZ;
UPDATE examinations.student_results r SET school_id = e.school_id
FROM examinations.examinations e WHERE e.examination_id = r.examination_id;
ALTER TABLE examinations.student_results ALTER COLUMN school_id SET NOT NULL;
CREATE INDEX ix_student_results_exam_class ON examinations.student_results (examination_id, class_id);
CREATE INDEX ix_student_results_student ON examinations.student_results (student_id);

ALTER TABLE examinations.report_cards
    ADD COLUMN school_id         UUID REFERENCES core.schools(school_id),
    ADD COLUMN class_id          UUID REFERENCES core.classes(class_id),
    ADD COLUMN grade_level_id    UUID REFERENCES core.grade_levels(grade_level_id),
    ADD COLUMN subjects_count    SMALLINT,
    ADD COLUMN class_size        SMALLINT,
    ADD COLUMN grade_level_size  SMALLINT,
    ADD COLUMN approved_by       UUID REFERENCES identity.users(user_id),
    ADD COLUMN approved_at       TIMESTAMPTZ,
    ADD COLUMN rejection_reason  TEXT;
UPDATE examinations.report_cards r SET school_id = e.school_id
FROM examinations.examinations e WHERE e.examination_id = r.examination_id;
ALTER TABLE examinations.report_cards ALTER COLUMN school_id SET NOT NULL;
-- DRAFT → APPROVED → PUBLISHED; REJECTED sends a class back for correction
ALTER TABLE examinations.report_cards DROP CONSTRAINT IF EXISTS report_cards_status_check;
ALTER TABLE examinations.report_cards ADD CONSTRAINT report_cards_status_check
    CHECK (status IN ('DRAFT','APPROVED','REJECTED','PUBLISHED'));
CREATE INDEX ix_report_cards_exam_class ON examinations.report_cards (examination_id, class_id);
CREATE INDEX ix_report_cards_student ON examinations.report_cards (student_id);

-- Comments may be written by users without an employee record (e.g. a head teacher account);
-- subject teacher comments name their subject. One comment per kind (and subject).
ALTER TABLE examinations.report_card_comments ALTER COLUMN employee_id DROP NOT NULL;
ALTER TABLE examinations.report_card_comments
    ADD COLUMN user_id    UUID REFERENCES identity.users(user_id),
    ADD COLUMN subject_id UUID REFERENCES academics.subjects(subject_id),
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now();
ALTER TABLE examinations.report_card_comments
    ADD CONSTRAINT uq_report_card_comment UNIQUE NULLS NOT DISTINCT (report_card_id, comment_type, subject_id);

-- ---------------------------------------------------------------------
-- 5. SMS when results are published.
-- ---------------------------------------------------------------------
INSERT INTO communications.notification_templates (school_id, template_name, channel, language_code, subject, message_body) VALUES
  (NULL, 'RESULTS_PUBLISHED', 'SMS', 'sw', 'Matokeo',
   '{{school_name}}: Matokeo ya {{examination_name}} ya {{student_name}} yametolewa. Wastani {{average}}% ({{grade}}){{division_text}}, nafasi {{position}}.'),
  (NULL, 'RESULTS_PUBLISHED', 'SMS', 'en', 'Results',
   '{{school_name}}: {{examination_name}} results for {{student_name}} are out. Average {{average}}% ({{grade}}){{division_text}}, position {{position}}.')
ON CONFLICT DO NOTHING;
