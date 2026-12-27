-- =====================================================================
-- 7. EXAMINATIONS — assessments, marks, grading, results
-- =====================================================================
CREATE TABLE examinations.grading_systems (
    grading_system_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id         UUID NOT NULL REFERENCES core.schools(school_id),
    level_id          UUID NOT NULL REFERENCES core.education_levels(level_id),
    system_name       VARCHAR(150) NOT NULL,
    grading_type      VARCHAR(20) NOT NULL DEFAULT 'PERCENTAGE' CHECK (grading_type IN ('PERCENTAGE','COMPETENCY')), -- ADDED
    best_n_subjects   SMALLINT,                      -- ADDED: e.g. best 7 for O-Level division
    uses_positions    BOOLEAN NOT NULL DEFAULT TRUE, -- ADDED: pre-primary usually FALSE
    is_active         BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE examinations.grade_scales (
    grade_scale_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    grading_system_id  UUID NOT NULL REFERENCES examinations.grading_systems(grading_system_id) ON DELETE CASCADE,
    minimum_percentage NUMERIC(5,2),                 -- NULL for competency scales
    maximum_percentage NUMERIC(5,2),
    grade              VARCHAR(50) NOT NULL,         -- A, B ... or EXCELLENT / DEVELOPING / NEEDS_IMPROVEMENT
    points             NUMERIC(4,1),
    remarks            VARCHAR(100),
    UNIQUE (grading_system_id, grade)
);

-- ADDED: divisions for O-Level / A-Level
CREATE TABLE examinations.division_scales (
    division_scale_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    grading_system_id UUID NOT NULL REFERENCES examinations.grading_systems(grading_system_id) ON DELETE CASCADE,
    division          VARCHAR(10) NOT NULL,          -- I, II, III, IV, 0
    minimum_points    NUMERIC(5,1) NOT NULL,
    maximum_points    NUMERIC(5,1) NOT NULL,
    UNIQUE (grading_system_id, division)
);

CREATE TABLE examinations.assessment_types (
    assessment_type_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id          UUID NOT NULL REFERENCES core.schools(school_id),
    name               VARCHAR(100) NOT NULL,
    code               VARCHAR(30)  NOT NULL,        -- ASSIGNMENT, TEST, MIDTERM, TERMINAL, ANNUAL, MOCK
    weight_percentage  NUMERIC(5,2),                 -- default weight; overridden per level below
    is_main_examination BOOLEAN NOT NULL DEFAULT FALSE, -- ADDED: main exams require an exam number
    UNIQUE (school_id, code)
);

-- ADDED: weights differ per education level (Baby Class vs O-Level)
CREATE TABLE examinations.assessment_weights (
    assessment_weight_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    level_id             UUID NOT NULL REFERENCES core.education_levels(level_id),
    assessment_type_id   UUID NOT NULL REFERENCES examinations.assessment_types(assessment_type_id),
    weight_percentage    NUMERIC(5,2) NOT NULL CHECK (weight_percentage BETWEEN 0 AND 100),
    UNIQUE (level_id, assessment_type_id)
);

CREATE TABLE examinations.examinations (
    examination_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    academic_year_id UUID NOT NULL REFERENCES core.academic_years(academic_year_id),
    term_id          UUID NOT NULL REFERENCES core.academic_terms(term_id),
    assessment_type_id UUID REFERENCES examinations.assessment_types(assessment_type_id), -- ADDED: links exam to weighting
    examination_name VARCHAR(150) NOT NULL,
    examination_type VARCHAR(50)  NOT NULL,          -- MIDTERM, TERMINAL, ANNUAL, MOCK
    start_date       DATE,
    end_date         DATE,
    status           VARCHAR(30) NOT NULL DEFAULT 'PLANNED'
                     CHECK (status IN ('PLANNED','REGISTRATION_OPEN','IN_PROGRESS','MARKING','RESULTS_PUBLISHED','CLOSED'))
);

CREATE TABLE examinations.examination_subjects (
    examination_subject_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    examination_id         UUID NOT NULL REFERENCES examinations.examinations(examination_id) ON DELETE CASCADE,
    subject_id             UUID NOT NULL REFERENCES academics.subjects(subject_id),
    maximum_marks          NUMERIC(6,2) NOT NULL CHECK (maximum_marks > 0),
    pass_marks             NUMERIC(6,2),
    UNIQUE (examination_id, subject_id)
);

-- ADDED: the fee rule that controls exam-number issuing
CREATE TABLE examinations.examination_clearance_rules (
    rule_id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    examination_id   UUID NOT NULL REFERENCES examinations.examinations(examination_id) ON DELETE CASCADE,
    grade_level_id   UUID REFERENCES core.grade_levels(grade_level_id),  -- NULL = all grade levels
    minimum_percent_paid NUMERIC(5,2) NOT NULL DEFAULT 100 CHECK (minimum_percent_paid BETWEEN 0 AND 100),
    include_arrears  BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE NULLS NOT DISTINCT (examination_id, grade_level_id)
);

CREATE TABLE examinations.examination_numbers (
    examination_number_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id            UUID NOT NULL REFERENCES students.students(student_id),
    examination_id        UUID NOT NULL REFERENCES examinations.examinations(examination_id),
    examination_number    VARCHAR(50) NOT NULL,      -- e.g. NSS-2027-T1-F2-0045
    issued_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    status                VARCHAR(30) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','CANCELLED')),
    issued_via            VARCHAR(30) NOT NULL DEFAULT 'AUTO_PAYMENT'
                          CHECK (issued_via IN ('AUTO_PAYMENT','MANUAL_OVERRIDE')),          -- ADDED
    override_by           UUID REFERENCES identity.users(user_id),                           -- ADDED
    override_reason       TEXT,                                                              -- ADDED
    UNIQUE (examination_id, examination_number),     -- unique per school & exam (exam belongs to one school)
    UNIQUE (examination_id, student_id),
    CHECK (issued_via = 'AUTO_PAYMENT' OR (override_by IS NOT NULL AND override_reason IS NOT NULL))
);

CREATE TABLE examinations.examination_schedules (
    schedule_id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    examination_subject_id UUID NOT NULL REFERENCES examinations.examination_subjects(examination_subject_id) ON DELETE CASCADE,
    class_id               UUID NOT NULL REFERENCES core.classes(class_id),
    examination_date       DATE NOT NULL,
    start_time             TIME NOT NULL,
    end_time               TIME NOT NULL,
    classroom_id           UUID REFERENCES core.classrooms(classroom_id),
    CHECK (end_time > start_time)
);

CREATE TABLE examinations.assessments (              -- assignments, tests (continuous assessment)
    assessment_id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    class_subject_id   UUID NOT NULL REFERENCES academics.class_subjects(class_subject_id),
    term_id            UUID NOT NULL REFERENCES core.academic_terms(term_id),
    assessment_type_id UUID NOT NULL REFERENCES examinations.assessment_types(assessment_type_id),
    examination_id     UUID REFERENCES examinations.examinations(examination_id),  -- ADDED: set when this is a main-exam paper
    title              VARCHAR(200) NOT NULL,
    instructions       TEXT,                         -- ADDED: assignment instructions
    attachment_url     TEXT,                         -- ADDED
    assessment_date    DATE,
    due_date           DATE,                         -- ADDED: assignments
    maximum_marks      NUMERIC(6,2) NOT NULL DEFAULT 100 CHECK (maximum_marks > 0),
    weight_percentage  NUMERIC(5,2),                 -- optional weight within its assessment type
    created_by         UUID NOT NULL REFERENCES hr.employees(employee_id),
    status             VARCHAR(30) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','PUBLISHED','CLOSED')),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_assessments_term ON examinations.assessments (term_id, class_subject_id);

CREATE TABLE examinations.student_assessments (
    student_assessment_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    assessment_id         UUID NOT NULL REFERENCES examinations.assessments(assessment_id) ON DELETE CASCADE,
    student_id            UUID NOT NULL REFERENCES students.students(student_id),
    marks_obtained        NUMERIC(6,2) CHECK (marks_obtained >= 0),
    competency_grade      VARCHAR(50),               -- ADDED: Baby Class / competency-based
    status                VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
                          CHECK (status IN ('DRAFT','SUBMITTED','ABSENT','EXEMPT')),  -- ADDED: draft before submit
    submission_url        TEXT,                      -- ADDED: online assignment submission
    teacher_comment       TEXT,                      -- ADDED
    entered_by            UUID REFERENCES hr.employees(employee_id),
    submitted_at          TIMESTAMPTZ,
    UNIQUE (assessment_id, student_id)
);
CREATE INDEX ix_student_assessments_student ON examinations.student_assessments (student_id);

CREATE TABLE examinations.student_results (           -- computed by the system
    result_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id      UUID NOT NULL REFERENCES students.students(student_id),
    examination_id  UUID NOT NULL REFERENCES examinations.examinations(examination_id),
    subject_id      UUID NOT NULL REFERENCES academics.subjects(subject_id),
    total_marks     NUMERIC(7,2),
    percentage      NUMERIC(5,2),
    grade           VARCHAR(50),
    points          NUMERIC(4,1),
    subject_position SMALLINT,                       -- ADDED
    approval_status VARCHAR(30) NOT NULL DEFAULT 'PENDING'
                    CHECK (approval_status IN ('PENDING','APPROVED','REJECTED','PUBLISHED')),
    UNIQUE (student_id, examination_id, subject_id)  -- one result per student, exam, subject
);

CREATE TABLE examinations.result_approvals (
    approval_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    result_id       UUID NOT NULL REFERENCES examinations.student_results(result_id) ON DELETE CASCADE,
    approved_by     UUID NOT NULL REFERENCES identity.users(user_id),
    approval_status VARCHAR(30) NOT NULL CHECK (approval_status IN ('APPROVED','REJECTED')),
    comments        TEXT,
    approved_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE examinations.report_cards (
    report_card_id  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id      UUID NOT NULL REFERENCES students.students(student_id),
    examination_id  UUID NOT NULL REFERENCES examinations.examinations(examination_id),
    overall_average NUMERIC(5,2),
    overall_grade   VARCHAR(50),
    total_points    NUMERIC(5,1),                    -- ADDED
    division        VARCHAR(10),                     -- ADDED
    class_position  SMALLINT,
    grade_level_position SMALLINT,                   -- ADDED: position across all streams
    days_present    SMALLINT,                        -- ADDED
    days_absent     SMALLINT,                        -- ADDED
    file_url        TEXT,                            -- ADDED: generated PDF
    status          VARCHAR(30) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','APPROVED','PUBLISHED')),
    generated_at    TIMESTAMPTZ,
    published_at    TIMESTAMPTZ,                     -- ADDED: parents see it only after publish
    UNIQUE (student_id, examination_id)
);

CREATE TABLE examinations.report_card_comments (
    comment_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    report_card_id UUID NOT NULL REFERENCES examinations.report_cards(report_card_id) ON DELETE CASCADE,
    employee_id    UUID NOT NULL REFERENCES hr.employees(employee_id),
    comment_type   VARCHAR(30) NOT NULL CHECK (comment_type IN ('CLASS_TEACHER','HEAD_TEACHER','SUBJECT_TEACHER')),
    comment_text   TEXT NOT NULL
);
