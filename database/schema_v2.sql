-- =====================================================================
-- School Management System — PostgreSQL schema v2
-- Modular monolith: one database, one PostgreSQL schema per module.
-- Multi-school: Baby Class -> Form 6.
-- PKs are UUID (application should generate UUIDv7; DB default is a fallback).
-- Lines marked  -- ADDED  are additions to the agreed design needed to make the
-- stated requirements work (exam-number clearance, drafts, divisions, etc.).
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE SCHEMA IF NOT EXISTS core;
CREATE SCHEMA IF NOT EXISTS identity;
CREATE SCHEMA IF NOT EXISTS hr;
CREATE SCHEMA IF NOT EXISTS students;
CREATE SCHEMA IF NOT EXISTS academics;
CREATE SCHEMA IF NOT EXISTS examinations;
CREATE SCHEMA IF NOT EXISTS finance;
CREATE SCHEMA IF NOT EXISTS payroll;
CREATE SCHEMA IF NOT EXISTS timetable;
CREATE SCHEMA IF NOT EXISTS events;
CREATE SCHEMA IF NOT EXISTS accounting;
CREATE SCHEMA IF NOT EXISTS communications;
CREATE SCHEMA IF NOT EXISTS audit;

-- =====================================================================
-- 1. CORE — schools, configuration, academic structure
-- =====================================================================
CREATE TABLE core.schools (
    school_id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_code         VARCHAR(30)  NOT NULL UNIQUE,
    school_name         VARCHAR(200) NOT NULL,
    registration_number VARCHAR(100),
    school_type         VARCHAR(50),               -- GOVERNMENT, PRIVATE, FAITH_BASED
    email               VARCHAR(150),
    phone               VARCHAR(30),
    address             TEXT,
    logo_url            TEXT,
    country_code        VARCHAR(5)  NOT NULL DEFAULT 'TZ',
    currency_code       VARCHAR(5)  NOT NULL DEFAULT 'TZS',
    is_active           BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE core.academic_years (
    academic_year_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    year_name        VARCHAR(30) NOT NULL,
    start_date       DATE NOT NULL,
    end_date         DATE NOT NULL,
    is_current       BOOLEAN NOT NULL DEFAULT FALSE,
    status           VARCHAR(30) NOT NULL DEFAULT 'PLANNED' CHECK (status IN ('PLANNED','ACTIVE','CLOSED')),
    UNIQUE (school_id, year_name),
    CHECK (end_date > start_date)
);
CREATE UNIQUE INDEX uq_one_current_year ON core.academic_years (school_id) WHERE is_current;

CREATE TABLE core.academic_terms (
    term_id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    academic_year_id UUID NOT NULL REFERENCES core.academic_years(academic_year_id),
    term_name        VARCHAR(50) NOT NULL,
    term_number      SMALLINT NOT NULL,
    start_date       DATE NOT NULL,
    end_date         DATE NOT NULL,
    status           VARCHAR(30) NOT NULL DEFAULT 'PLANNED' CHECK (status IN ('PLANNED','ACTIVE','CLOSED')),
    UNIQUE (academic_year_id, term_number),
    CHECK (end_date > start_date)
);

CREATE TABLE core.education_levels (                 -- Pre-primary, Primary, O-Level, A-Level
    level_id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id       UUID NOT NULL REFERENCES core.schools(school_id),
    level_name      VARCHAR(100) NOT NULL,
    level_code      VARCHAR(30)  NOT NULL,
    sequence_number SMALLINT NOT NULL,
    UNIQUE (school_id, level_code)
);

CREATE TABLE core.grade_levels (                     -- Baby Class, Middle Class, Std 1, Form 1, Form 5 ...
    grade_level_id  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    level_id        UUID NOT NULL REFERENCES core.education_levels(level_id),
    grade_name      VARCHAR(100) NOT NULL,
    grade_code      VARCHAR(30)  NOT NULL,
    sequence_number SMALLINT NOT NULL,               -- drives promotion order
    UNIQUE (level_id, grade_code)
);

CREATE TABLE core.streams (                          -- A, B, Blue, Green
    stream_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id   UUID NOT NULL REFERENCES core.schools(school_id),
    stream_name VARCHAR(50) NOT NULL,
    stream_code VARCHAR(20) NOT NULL,
    UNIQUE (school_id, stream_code)
);

CREATE TABLE core.classes (                          -- Form 1A, Standard 5A
    class_id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    grade_level_id   UUID NOT NULL REFERENCES core.grade_levels(grade_level_id),
    stream_id        UUID REFERENCES core.streams(stream_id),
    academic_year_id UUID NOT NULL REFERENCES core.academic_years(academic_year_id), -- ADDED: Form 1A differs per year
    class_teacher_id UUID,                                                           -- ADDED: FK to hr.employees (added below)
    class_name       VARCHAR(100) NOT NULL,
    capacity         SMALLINT,
    status           VARCHAR(30) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','INACTIVE')),
    UNIQUE (academic_year_id, grade_level_id, stream_id)
);

CREATE TABLE core.classrooms (
    classroom_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id    UUID NOT NULL REFERENCES core.schools(school_id),
    room_name    VARCHAR(100) NOT NULL,
    room_code    VARCHAR(30)  NOT NULL,
    room_type    VARCHAR(30)  NOT NULL DEFAULT 'CLASSROOM',      -- ADDED: CLASSROOM, LAB, COMPUTER_LAB, HALL (practicals)
    capacity     SMALLINT,
    UNIQUE (school_id, room_code)
);

CREATE TABLE core.school_settings (
    setting_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID NOT NULL REFERENCES core.schools(school_id),
    setting_key   VARCHAR(100) NOT NULL,
    setting_value TEXT,
    data_type     VARCHAR(20) NOT NULL DEFAULT 'STRING' CHECK (data_type IN ('STRING','NUMBER','BOOLEAN','JSON','DATE')),
    UNIQUE (school_id, setting_key)
);

-- =====================================================================
-- 2. IDENTITY — users, roles, permissions
-- =====================================================================
CREATE TABLE identity.users (
    user_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID REFERENCES core.schools(school_id),   -- NULL for Super Administrator
    username      VARCHAR(100) NOT NULL UNIQUE,
    email         VARCHAR(150) UNIQUE,
    phone         VARCHAR(30),
    password_hash TEXT NOT NULL,
    is_active     BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_users_phone ON identity.users (phone);

CREATE TABLE identity.roles (
    role_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id   UUID REFERENCES core.schools(school_id),     -- NULL = system role (e.g. Super Administrator)
    role_name   VARCHAR(100) NOT NULL,
    description TEXT,
    UNIQUE NULLS NOT DISTINCT (school_id, role_name)
);

CREATE TABLE identity.permissions (
    permission_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    permission_code VARCHAR(100) NOT NULL UNIQUE,     -- e.g. FINANCE_PAYMENT_REVERSE
    module_name     VARCHAR(50)  NOT NULL,
    description     TEXT
);

CREATE TABLE identity.user_roles (
    user_role_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID NOT NULL REFERENCES identity.users(user_id) ON DELETE CASCADE,
    role_id      UUID NOT NULL REFERENCES identity.roles(role_id),
    UNIQUE (user_id, role_id)
);

CREATE TABLE identity.role_permissions (
    role_permission_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    role_id            UUID NOT NULL REFERENCES identity.roles(role_id) ON DELETE CASCADE,
    permission_id      UUID NOT NULL REFERENCES identity.permissions(permission_id),
    UNIQUE (role_id, permission_id)
);

CREATE TABLE identity.user_sessions (
    session_id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            UUID NOT NULL REFERENCES identity.users(user_id) ON DELETE CASCADE,
    refresh_token_hash TEXT NOT NULL UNIQUE,
    expires_at         TIMESTAMPTZ NOT NULL,
    revoked_at         TIMESTAMPTZ,                  -- ADDED: logout / forced sign-out
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE identity.user_profiles (
    profile_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID NOT NULL UNIQUE REFERENCES identity.users(user_id) ON DELETE CASCADE,
    first_name    VARCHAR(100),
    last_name     VARCHAR(100),
    profile_photo TEXT
);

-- =====================================================================
-- 3. HR — employees (all workers, including teachers)
--    (created before students/academics because many tables reference employees)
-- =====================================================================
CREATE TABLE hr.departments (
    department_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id       UUID NOT NULL REFERENCES core.schools(school_id),
    department_name VARCHAR(100) NOT NULL,
    UNIQUE (school_id, department_name)
);

CREATE TABLE hr.job_positions (
    position_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID NOT NULL REFERENCES core.schools(school_id),
    position_name VARCHAR(100) NOT NULL,
    department_id UUID REFERENCES hr.departments(department_id),
    UNIQUE (school_id, position_name)
);

CREATE TABLE hr.employees (
    employee_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id         UUID NOT NULL REFERENCES core.schools(school_id),
    user_id           UUID UNIQUE REFERENCES identity.users(user_id),   -- ADDED: login account
    employee_number   VARCHAR(50)  NOT NULL,
    first_name        VARCHAR(100) NOT NULL,
    middle_name       VARCHAR(100),
    last_name         VARCHAR(100) NOT NULL,
    gender            VARCHAR(20),
    date_of_birth     DATE,
    phone             VARCHAR(30),
    email             VARCHAR(150),
    department_id     UUID REFERENCES hr.departments(department_id),
    position_id       UUID REFERENCES hr.job_positions(position_id),
    employment_date   DATE,
    employment_status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE'
                      CHECK (employment_status IN ('ACTIVE','ON_LEAVE','SUSPENDED','TERMINATED','RETIRED')),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (school_id, employee_number)
);

ALTER TABLE core.classes
    ADD CONSTRAINT fk_classes_class_teacher FOREIGN KEY (class_teacher_id) REFERENCES hr.employees(employee_id);

CREATE TABLE hr.employee_contracts (
    contract_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id   UUID NOT NULL REFERENCES hr.employees(employee_id),
    contract_type VARCHAR(30) NOT NULL,              -- PERMANENT, CONTRACT, PART_TIME
    start_date    DATE NOT NULL,
    end_date      DATE,
    basic_salary  NUMERIC(14,2) NOT NULL CHECK (basic_salary >= 0),
    status        VARCHAR(30) NOT NULL DEFAULT 'ACTIVE'
);

CREATE TABLE hr.employee_qualifications (
    qualification_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id        UUID NOT NULL REFERENCES hr.employees(employee_id) ON DELETE CASCADE,
    qualification_name VARCHAR(150) NOT NULL,
    institution        VARCHAR(150),
    completion_year    SMALLINT
);

CREATE TABLE hr.teacher_profiles (
    teacher_profile_id  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id         UUID NOT NULL UNIQUE REFERENCES hr.employees(employee_id) ON DELETE CASCADE,
    registration_number VARCHAR(100),               -- teacher registration number
    specialization      VARCHAR(150),
    max_periods_per_week SMALLINT                   -- ADDED: timetable load limit
);

CREATE TABLE hr.employee_attendance (
    attendance_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id     UUID NOT NULL REFERENCES hr.employees(employee_id),
    attendance_date DATE NOT NULL,
    check_in        TIME,
    check_out       TIME,
    status          VARCHAR(30) NOT NULL CHECK (status IN ('PRESENT','ABSENT','LATE','ON_LEAVE')),
    UNIQUE (employee_id, attendance_date)
);

CREATE TABLE hr.employee_leave_types (
    leave_type_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID NOT NULL REFERENCES core.schools(school_id),
    leave_name    VARCHAR(100) NOT NULL,
    annual_days   SMALLINT NOT NULL,
    is_paid       BOOLEAN NOT NULL DEFAULT TRUE,     -- ADDED: unpaid leave affects payroll
    UNIQUE (school_id, leave_name)
);

CREATE TABLE hr.employee_leave_requests (
    leave_request_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id      UUID NOT NULL REFERENCES hr.employees(employee_id),
    leave_type_id    UUID NOT NULL REFERENCES hr.employee_leave_types(leave_type_id),
    start_date       DATE NOT NULL,
    end_date         DATE NOT NULL,
    approval_status  VARCHAR(30) NOT NULL DEFAULT 'PENDING' CHECK (approval_status IN ('PENDING','APPROVED','REJECTED','CANCELLED')),
    CHECK (end_date >= start_date)
);

CREATE TABLE hr.employee_documents (
    document_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id   UUID NOT NULL REFERENCES hr.employees(employee_id) ON DELETE CASCADE,
    document_type VARCHAR(50) NOT NULL,
    file_url      TEXT NOT NULL,
    uploaded_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- =====================================================================
-- 4. ACADEMICS (part 1) — subjects & combinations
--    (needed before student enrollments reference combinations)
-- =====================================================================
CREATE TABLE academics.subjects (
    subject_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    subject_code     VARCHAR(30) NOT NULL,
    subject_name     VARCHAR(150) NOT NULL,
    subject_category VARCHAR(50),                    -- CORE, SCIENCE, ARTS, LANGUAGE, PRACTICAL
    description      TEXT,
    is_active        BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (school_id, subject_code)
);

CREATE TABLE academics.subject_combinations (        -- PCM, PCB, HGL, EGM ...
    combination_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    combination_code VARCHAR(20) NOT NULL,
    combination_name VARCHAR(150),
    level_id         UUID NOT NULL REFERENCES core.education_levels(level_id),
    UNIQUE (school_id, combination_code)
);

CREATE TABLE academics.combination_subjects (
    combination_subject_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    combination_id         UUID NOT NULL REFERENCES academics.subject_combinations(combination_id) ON DELETE CASCADE,
    subject_id             UUID NOT NULL REFERENCES academics.subjects(subject_id),
    subject_type           VARCHAR(30) NOT NULL DEFAULT 'PRINCIPAL' CHECK (subject_type IN ('PRINCIPAL','SUBSIDIARY','COMPULSORY')),
    UNIQUE (combination_id, subject_id)
);

-- =====================================================================
-- 5. STUDENTS
-- =====================================================================
CREATE TABLE students.students (
    student_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    user_id          UUID UNIQUE REFERENCES identity.users(user_id),    -- ADDED: student portal login
    admission_number VARCHAR(50)  NOT NULL,
    first_name       VARCHAR(100) NOT NULL,
    middle_name      VARCHAR(100),
    last_name        VARCHAR(100) NOT NULL,
    gender           VARCHAR(20),
    date_of_birth    DATE,
    nationality      VARCHAR(100),
    admission_date   DATE,
    profile_photo    TEXT,
    status           VARCHAR(30) NOT NULL DEFAULT 'ACTIVE'
                     CHECK (status IN ('ACTIVE','GRADUATED','TRANSFERRED_OUT','DROPPED','SUSPENDED')),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (school_id, admission_number)
);

CREATE TABLE students.guardians (
    guardian_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id   UUID NOT NULL REFERENCES core.schools(school_id),
    user_id     UUID REFERENCES identity.users(user_id),               -- ADDED: parent portal login
    first_name  VARCHAR(100) NOT NULL,
    last_name   VARCHAR(100) NOT NULL,
    phone       VARCHAR(30)  NOT NULL,
    email       VARCHAR(150),
    occupation  VARCHAR(100),
    address     TEXT
);
CREATE INDEX ix_guardians_phone ON students.guardians (school_id, phone);

CREATE TABLE students.student_guardians (
    student_guardian_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id          UUID NOT NULL REFERENCES students.students(student_id) ON DELETE CASCADE,
    guardian_id         UUID NOT NULL REFERENCES students.guardians(guardian_id) ON DELETE CASCADE,
    relationship        VARCHAR(30) NOT NULL,
    is_primary_contact  BOOLEAN NOT NULL DEFAULT FALSE,
    is_fee_responsible  BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (student_id, guardian_id)
);
CREATE UNIQUE INDEX uq_one_primary_contact ON students.student_guardians (student_id) WHERE is_primary_contact;

CREATE TABLE students.student_enrollments (
    enrollment_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id       UUID NOT NULL REFERENCES students.students(student_id),
    academic_year_id UUID NOT NULL REFERENCES core.academic_years(academic_year_id),
    class_id         UUID NOT NULL REFERENCES core.classes(class_id),
    combination_id   UUID REFERENCES academics.subject_combinations(combination_id), -- ADDED: A-Level combination
    is_boarder       BOOLEAN NOT NULL DEFAULT FALSE,                                 -- ADDED: boarding fees
    enrollment_date  DATE NOT NULL DEFAULT CURRENT_DATE,
    status           VARCHAR(30) NOT NULL DEFAULT 'ACTIVE'
                     CHECK (status IN ('ACTIVE','PROMOTED','REPEATED','GRADUATED','TRANSFERRED','WITHDRAWN')),
    UNIQUE (student_id, academic_year_id)            -- no duplicate enrollment in a year
);
CREATE INDEX ix_enrollments_class ON students.student_enrollments (class_id);

CREATE TABLE students.student_transfers (
    transfer_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id    UUID NOT NULL REFERENCES students.students(student_id),
    from_class_id UUID REFERENCES core.classes(class_id),
    to_class_id   UUID REFERENCES core.classes(class_id),
    transfer_date DATE NOT NULL,
    reason        TEXT
);

CREATE TABLE students.student_documents (
    document_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id    UUID NOT NULL REFERENCES students.students(student_id) ON DELETE CASCADE,
    document_type VARCHAR(50) NOT NULL,              -- BIRTH_CERTIFICATE, PREVIOUS_RESULTS, TRANSFER_LETTER
    file_url      TEXT NOT NULL,
    uploaded_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE students.student_addresses (
    address_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id UUID NOT NULL REFERENCES students.students(student_id) ON DELETE CASCADE,
    address    TEXT,
    region     VARCHAR(100),
    district   VARCHAR(100),
    ward       VARCHAR(100)
);

CREATE TABLE students.student_medical_records (
    medical_record_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id        UUID NOT NULL REFERENCES students.students(student_id) ON DELETE CASCADE,
    record_type       VARCHAR(50) NOT NULL,          -- ALLERGY, CONDITION, VACCINATION
    description       TEXT NOT NULL,
    recorded_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE students.student_attendance (
    attendance_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id      UUID NOT NULL REFERENCES students.students(student_id),
    class_id        UUID NOT NULL REFERENCES core.classes(class_id),
    attendance_date DATE NOT NULL,
    status          VARCHAR(20) NOT NULL CHECK (status IN ('PRESENT','ABSENT','LATE','EXCUSED')),
    remarks         TEXT,
    UNIQUE (student_id, attendance_date)
);
CREATE INDEX ix_student_attendance_class_date ON students.student_attendance (class_id, attendance_date);

CREATE TABLE students.student_disciplinary_records (
    record_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id    UUID NOT NULL REFERENCES students.students(student_id),
    incident_date DATE NOT NULL,
    description   TEXT NOT NULL,
    action_taken  TEXT
);

-- =====================================================================
-- 6. ACADEMICS (part 2) — curriculum, class subjects, teacher assignments
-- =====================================================================
CREATE TABLE academics.curriculums (
    curriculum_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id       UUID NOT NULL REFERENCES core.schools(school_id),
    curriculum_name VARCHAR(150) NOT NULL,
    curriculum_code VARCHAR(30)  NOT NULL,
    description     TEXT,
    UNIQUE (school_id, curriculum_code)
);

CREATE TABLE academics.curriculum_levels (
    curriculum_level_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    curriculum_id       UUID NOT NULL REFERENCES academics.curriculums(curriculum_id) ON DELETE CASCADE,
    level_id            UUID NOT NULL REFERENCES core.education_levels(level_id),
    UNIQUE (curriculum_id, level_id)
);

CREATE TABLE academics.curriculum_subjects (
    curriculum_subject_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    curriculum_id         UUID NOT NULL REFERENCES academics.curriculums(curriculum_id) ON DELETE CASCADE,
    grade_level_id        UUID NOT NULL REFERENCES core.grade_levels(grade_level_id),
    subject_id            UUID NOT NULL REFERENCES academics.subjects(subject_id),
    is_compulsory         BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (curriculum_id, grade_level_id, subject_id)
);

CREATE TABLE academics.class_subjects (
    class_subject_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    class_id         UUID NOT NULL REFERENCES core.classes(class_id),
    subject_id       UUID NOT NULL REFERENCES academics.subjects(subject_id),
    academic_year_id UUID NOT NULL REFERENCES core.academic_years(academic_year_id),
    periods_per_week SMALLINT NOT NULL DEFAULT 4,    -- ADDED: input for timetable generation
    double_periods   SMALLINT NOT NULL DEFAULT 0,    -- ADDED: practicals
    requires_room_type VARCHAR(30),                  -- ADDED: e.g. LAB
    is_active        BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (class_id, subject_id, academic_year_id)
);

-- ADDED: optional / elective subjects chosen by individual students (O-Level electives)
CREATE TABLE academics.student_subject_selections (
    selection_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    enrollment_id    UUID NOT NULL REFERENCES students.student_enrollments(enrollment_id) ON DELETE CASCADE,
    class_subject_id UUID NOT NULL REFERENCES academics.class_subjects(class_subject_id),
    UNIQUE (enrollment_id, class_subject_id)
);

CREATE TABLE academics.teacher_assignments (
    assignment_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id      UUID NOT NULL REFERENCES hr.employees(employee_id),
    class_subject_id UUID NOT NULL REFERENCES academics.class_subjects(class_subject_id),
    academic_year_id UUID NOT NULL REFERENCES core.academic_years(academic_year_id),
    term_id          UUID REFERENCES core.academic_terms(term_id),   -- NULL = whole year
    assigned_date    DATE NOT NULL DEFAULT CURRENT_DATE,
    status           VARCHAR(30) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','ENDED')),
    UNIQUE NULLS NOT DISTINCT (class_subject_id, term_id, employee_id)
);

CREATE TABLE academics.academic_calendars (
    calendar_id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    academic_year_id UUID NOT NULL REFERENCES core.academic_years(academic_year_id),
    calendar_name    VARCHAR(150) NOT NULL,
    status           VARCHAR(30) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','PUBLISHED'))
);

CREATE TABLE academics.academic_calendar_items (
    item_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    calendar_id   UUID NOT NULL REFERENCES academics.academic_calendars(calendar_id) ON DELETE CASCADE,
    term_id       UUID REFERENCES core.academic_terms(term_id),
    title         VARCHAR(200) NOT NULL,
    start_date    DATE NOT NULL,
    end_date      DATE,
    activity_type VARCHAR(50) NOT NULL               -- OPENING, MIDTERM_BREAK, EXAMS, CLOSING, HOLIDAY
);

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

-- =====================================================================
-- 9. PAYROLL
-- =====================================================================
CREATE TABLE payroll.salary_structures (
    salary_structure_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id           UUID NOT NULL REFERENCES core.schools(school_id),
    structure_name      VARCHAR(150) NOT NULL,
    UNIQUE (school_id, structure_name)
);

CREATE TABLE payroll.salary_components (
    component_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),   -- ADDED: each school configures its own
    component_code   VARCHAR(30) NOT NULL,          -- ADDED: BASIC, HOUSING, PAYE, NSSF, WCF, SDL, HESLB, LOAN
    component_name   VARCHAR(100) NOT NULL,
    component_type   VARCHAR(30) NOT NULL CHECK (component_type IN ('EARNING','DEDUCTION','EMPLOYER_CONTRIBUTION')),
    calculation_type VARCHAR(30) NOT NULL CHECK (calculation_type IN ('FIXED','PERCENT_OF_BASIC','PERCENT_OF_GROSS','TAX_TABLE')),
    is_taxable       BOOLEAN NOT NULL DEFAULT TRUE,
    is_statutory     BOOLEAN NOT NULL DEFAULT FALSE, -- ADDED
    UNIQUE (school_id, component_code)
);

-- ADDED: effective-dated rates so statutory changes are data, not code
CREATE TABLE payroll.component_rates (
    rate_id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    component_id   UUID NOT NULL REFERENCES payroll.salary_components(component_id) ON DELETE CASCADE,
    effective_from DATE NOT NULL,
    effective_to   DATE,
    lower_bound    NUMERIC(14,2),                    -- tax bracket bounds (TAX_TABLE only)
    upper_bound    NUMERIC(14,2),
    fixed_amount   NUMERIC(14,2) NOT NULL DEFAULT 0, -- base tax for the bracket / fixed value
    rate_percent   NUMERIC(7,4) NOT NULL DEFAULT 0
);

-- ADDED: which components belong to a structure, with default amounts
CREATE TABLE payroll.salary_structure_components (
    structure_component_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    salary_structure_id    UUID NOT NULL REFERENCES payroll.salary_structures(salary_structure_id) ON DELETE CASCADE,
    component_id           UUID NOT NULL REFERENCES payroll.salary_components(component_id),
    default_amount         NUMERIC(14,2),
    UNIQUE (salary_structure_id, component_id)
);

CREATE TABLE payroll.employee_salary_assignments (
    assignment_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id         UUID NOT NULL REFERENCES hr.employees(employee_id),
    salary_structure_id UUID NOT NULL REFERENCES payroll.salary_structures(salary_structure_id),
    basic_salary        NUMERIC(14,2) NOT NULL CHECK (basic_salary >= 0),
    effective_from      DATE NOT NULL,
    effective_to        DATE
);

CREATE TABLE payroll.payroll_periods (
    period_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id   UUID NOT NULL REFERENCES core.schools(school_id),
    period_name VARCHAR(50) NOT NULL,                -- "January 2027"
    start_date  DATE NOT NULL,
    end_date    DATE NOT NULL,
    status      VARCHAR(30) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','CLOSED')),
    UNIQUE (school_id, start_date)
);

CREATE TABLE payroll.payroll_runs (
    payroll_run_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    period_id      UUID NOT NULL REFERENCES payroll.payroll_periods(period_id),
    run_number     SMALLINT NOT NULL DEFAULT 1,
    status         VARCHAR(30) NOT NULL DEFAULT 'DRAFT'
                   CHECK (status IN ('DRAFT','CALCULATED','APPROVED','PAID','CANCELLED')),
    processed_by   UUID REFERENCES identity.users(user_id),
    approved_by    UUID REFERENCES identity.users(user_id),
    approved_at    TIMESTAMPTZ,                      -- ADDED
    UNIQUE (period_id, run_number)
);

CREATE TABLE payroll.payroll_records (
    payroll_record_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payroll_run_id    UUID NOT NULL REFERENCES payroll.payroll_runs(payroll_run_id) ON DELETE CASCADE,
    employee_id       UUID NOT NULL REFERENCES hr.employees(employee_id),
    basic_salary      NUMERIC(14,2) NOT NULL,
    gross_salary      NUMERIC(14,2) NOT NULL,
    total_deductions  NUMERIC(14,2) NOT NULL,
    net_salary        NUMERIC(14,2) NOT NULL,
    payslip_url       TEXT,                          -- ADDED
    UNIQUE (payroll_run_id, employee_id),            -- one record per employee per run
    CHECK (net_salary = gross_salary - total_deductions)
);

CREATE TABLE payroll.payroll_record_items (
    item_id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payroll_record_id UUID NOT NULL REFERENCES payroll.payroll_records(payroll_record_id) ON DELETE CASCADE,
    component_id      UUID NOT NULL REFERENCES payroll.salary_components(component_id),
    amount            NUMERIC(14,2) NOT NULL,
    UNIQUE (payroll_record_id, component_id)
);

CREATE TABLE payroll.payroll_payments (
    payroll_payment_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payroll_record_id  UUID NOT NULL REFERENCES payroll.payroll_records(payroll_record_id),
    payment_reference  VARCHAR(100),
    amount             NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    payment_date       DATE NOT NULL,
    status             VARCHAR(30) NOT NULL DEFAULT 'PAID' CHECK (status IN ('PENDING','PAID','FAILED'))
);

-- =====================================================================
-- 10. TIMETABLE
-- =====================================================================
CREATE TABLE timetable.periods (
    period_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id   UUID NOT NULL REFERENCES core.schools(school_id),
    level_id    UUID REFERENCES core.education_levels(level_id),  -- ADDED: Baby Class has a shorter day
    period_name VARCHAR(50) NOT NULL,                -- "Period 1", "Tea Break"
    sequence_number SMALLINT NOT NULL,               -- ADDED
    start_time  TIME NOT NULL,
    end_time    TIME NOT NULL,
    is_break    BOOLEAN NOT NULL DEFAULT FALSE,      -- ADDED
    CHECK (end_time > start_time),
    UNIQUE NULLS NOT DISTINCT (school_id, level_id, sequence_number)
);

CREATE TABLE timetable.timetable_versions (
    version_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id        UUID NOT NULL REFERENCES core.schools(school_id),
    academic_year_id UUID NOT NULL REFERENCES core.academic_years(academic_year_id),
    term_id          UUID REFERENCES core.academic_terms(term_id),
    version_name     VARCHAR(100) NOT NULL,
    status           VARCHAR(30) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','PUBLISHED','ARCHIVED')),
    generated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_one_published_timetable ON timetable.timetable_versions (school_id, term_id)
    WHERE status = 'PUBLISHED';

CREATE TABLE timetable.timetable_entries (
    entry_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    version_id   UUID NOT NULL REFERENCES timetable.timetable_versions(version_id) ON DELETE CASCADE,
    class_id     UUID NOT NULL REFERENCES core.classes(class_id),
    subject_id   UUID NOT NULL REFERENCES academics.subjects(subject_id),
    teacher_id   UUID NOT NULL REFERENCES hr.employees(employee_id),
    classroom_id UUID REFERENCES core.classrooms(classroom_id),
    period_id    UUID NOT NULL REFERENCES timetable.periods(period_id),
    day_of_week  SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    UNIQUE (version_id, day_of_week, period_id, class_id),     -- class not double-booked
    UNIQUE (version_id, day_of_week, period_id, teacher_id)    -- teacher not double-booked
);
CREATE UNIQUE INDEX uq_timetable_room ON timetable.timetable_entries (version_id, day_of_week, period_id, classroom_id)
    WHERE classroom_id IS NOT NULL;                             -- room not double-booked

CREATE TABLE timetable.timetable_exceptions (
    exception_id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    entry_id               UUID NOT NULL REFERENCES timetable.timetable_entries(entry_id) ON DELETE CASCADE,
    exception_date         DATE NOT NULL,
    reason                 TEXT,
    replacement_teacher_id UUID REFERENCES hr.employees(employee_id),
    UNIQUE (entry_id, exception_date)
);

CREATE TABLE timetable.room_availability (
    availability_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    classroom_id    UUID NOT NULL REFERENCES core.classrooms(classroom_id) ON DELETE CASCADE,
    day_of_week     SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    period_id       UUID NOT NULL REFERENCES timetable.periods(period_id),
    is_available    BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (classroom_id, day_of_week, period_id)
);

-- =====================================================================
-- 11. EVENTS — calendar & announcements
-- =====================================================================
CREATE TABLE events.school_events (
    event_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id      UUID NOT NULL REFERENCES core.schools(school_id),
    title          VARCHAR(200) NOT NULL,
    description    TEXT,
    event_type     VARCHAR(50) NOT NULL,             -- MEETING, SPORTS, TRIP, GRADUATION, EXAM, OPENING, CLOSING
    start_datetime TIMESTAMPTZ NOT NULL,
    end_datetime   TIMESTAMPTZ,
    location       VARCHAR(200),
    notify_parents BOOLEAN NOT NULL DEFAULT FALSE,   -- ADDED
    created_by     UUID REFERENCES identity.users(user_id)
);
CREATE INDEX ix_events_school_start ON events.school_events (school_id, start_datetime);

CREATE TABLE events.event_audiences (
    audience_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id      UUID NOT NULL REFERENCES events.school_events(event_id) ON DELETE CASCADE,
    audience_type VARCHAR(30) NOT NULL CHECK (audience_type IN ('ALL','PARENTS','STAFF','STUDENTS','CLASS','GRADE_LEVEL')),
    class_id      UUID REFERENCES core.classes(class_id),
    grade_level_id UUID REFERENCES core.grade_levels(grade_level_id)   -- ADDED
);

CREATE TABLE events.event_participants (
    participant_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id          UUID NOT NULL REFERENCES events.school_events(event_id) ON DELETE CASCADE,
    user_id           UUID NOT NULL REFERENCES identity.users(user_id),
    attendance_status VARCHAR(30) NOT NULL DEFAULT 'INVITED' CHECK (attendance_status IN ('INVITED','CONFIRMED','DECLINED','ATTENDED')),
    UNIQUE (event_id, user_id)
);

CREATE TABLE events.announcements (
    announcement_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id       UUID NOT NULL REFERENCES core.schools(school_id),
    title           VARCHAR(200) NOT NULL,
    content         TEXT NOT NULL,
    published_at    TIMESTAMPTZ,
    expires_at      TIMESTAMPTZ,
    created_by      UUID REFERENCES identity.users(user_id)
);

CREATE TABLE events.announcement_audiences (
    audience_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    announcement_id UUID NOT NULL REFERENCES events.announcements(announcement_id) ON DELETE CASCADE,
    audience_type   VARCHAR(30) NOT NULL CHECK (audience_type IN ('ALL','PARENTS','STAFF','STUDENTS','CLASS','GRADE_LEVEL')),
    class_id        UUID REFERENCES core.classes(class_id),
    grade_level_id  UUID REFERENCES core.grade_levels(grade_level_id)  -- ADDED
);

CREATE TABLE events.school_holidays (
    holiday_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id    UUID NOT NULL REFERENCES core.schools(school_id),
    holiday_name VARCHAR(150) NOT NULL,
    start_date   DATE NOT NULL,
    end_date     DATE NOT NULL,
    CHECK (end_date >= start_date)
);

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

-- =====================================================================
-- 13. COMMUNICATIONS — SMS, email, push
-- =====================================================================
CREATE TABLE communications.notification_templates (
    template_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID REFERENCES core.schools(school_id),   -- NULL = system default template
    template_name VARCHAR(100) NOT NULL,             -- FEE_DUE, PAYMENT_RECEIVED, EXAM_NUMBER_ISSUED, RESULTS_PUBLISHED
    channel       VARCHAR(20) NOT NULL CHECK (channel IN ('SMS','EMAIL','PUSH','IN_APP','WHATSAPP')),
    language_code VARCHAR(5) NOT NULL DEFAULT 'sw', -- ADDED: sw / en
    subject       VARCHAR(200),
    message_body  TEXT NOT NULL,                     -- with placeholders e.g. {{student_name}}
    UNIQUE NULLS NOT DISTINCT (school_id, template_name, channel, language_code)
);

CREATE TABLE communications.notifications (
    notification_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id         UUID NOT NULL REFERENCES core.schools(school_id),
    title             VARCHAR(200),
    message           TEXT NOT NULL,
    notification_type VARCHAR(50) NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE communications.notification_recipients (
    recipient_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_id UUID NOT NULL REFERENCES communications.notifications(notification_id) ON DELETE CASCADE,
    user_id         UUID REFERENCES identity.users(user_id),
    phone           VARCHAR(30),                     -- ADDED: parents without an account still get SMS
    delivery_status VARCHAR(20) NOT NULL DEFAULT 'QUEUED' CHECK (delivery_status IN ('QUEUED','SENT','DELIVERED','FAILED')),
    attempts        SMALLINT NOT NULL DEFAULT 0,     -- ADDED: retries
    read_at         TIMESTAMPTZ,
    CHECK (user_id IS NOT NULL OR phone IS NOT NULL)
);
CREATE INDEX ix_recipients_queued ON communications.notification_recipients (delivery_status) WHERE delivery_status = 'QUEUED';

CREATE TABLE communications.notification_logs (
    log_id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id       UUID NOT NULL REFERENCES communications.notification_recipients(recipient_id) ON DELETE CASCADE,
    channel            VARCHAR(20) NOT NULL,
    provider_reference VARCHAR(100),
    status             VARCHAR(20) NOT NULL,
    sent_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE communications.communication_preferences (
    preference_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id           UUID NOT NULL REFERENCES identity.users(user_id) ON DELETE CASCADE,
    channel           VARCHAR(20) NOT NULL,
    notification_type VARCHAR(50) NOT NULL,
    enabled           BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (user_id, channel, notification_type)
);

-- =====================================================================
-- 14. AUDIT & APPROVALS
-- =====================================================================
CREATE TABLE audit.activity_logs (
    log_id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id   UUID REFERENCES core.schools(school_id),
    user_id     UUID REFERENCES identity.users(user_id),
    action      VARCHAR(30) NOT NULL,                -- CREATE, UPDATE, DELETE, LOGIN, APPROVE, REVERSE, PUBLISH
    module_name VARCHAR(50) NOT NULL,
    entity_type VARCHAR(100),
    entity_id   UUID,
    ip_address  VARCHAR(45),                         -- ADDED
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_activity_entity ON audit.activity_logs (entity_type, entity_id);
CREATE INDEX ix_activity_school_time ON audit.activity_logs (school_id, created_at);

CREATE TABLE audit.record_changes (
    change_id  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    log_id     UUID NOT NULL REFERENCES audit.activity_logs(log_id) ON DELETE CASCADE,
    old_values JSONB,
    new_values JSONB
);

CREATE TABLE audit.approval_workflows (
    workflow_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID NOT NULL REFERENCES core.schools(school_id),
    workflow_name VARCHAR(100) NOT NULL,             -- RESULT_PUBLICATION, PAYMENT_REVERSAL, PAYROLL_APPROVAL, EXPENSE_APPROVAL
    module_name   VARCHAR(50) NOT NULL,
    UNIQUE (school_id, workflow_name)
);

CREATE TABLE audit.approval_steps (
    step_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workflow_id UUID NOT NULL REFERENCES audit.approval_workflows(workflow_id) ON DELETE CASCADE,
    step_number SMALLINT NOT NULL,
    role_id     UUID NOT NULL REFERENCES identity.roles(role_id),
    UNIQUE (workflow_id, step_number)
);

CREATE TABLE audit.approval_requests (
    request_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workflow_id  UUID NOT NULL REFERENCES audit.approval_workflows(workflow_id),
    entity_type  VARCHAR(100) NOT NULL,
    entity_id    UUID NOT NULL,
    current_step SMALLINT NOT NULL DEFAULT 1,        -- ADDED
    status       VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED')),
    requested_by UUID REFERENCES identity.users(user_id),  -- ADDED
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()  -- ADDED
);
CREATE UNIQUE INDEX uq_open_approval ON audit.approval_requests (workflow_id, entity_type, entity_id)
    WHERE status = 'PENDING';

CREATE TABLE audit.approval_actions (
    action_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id  UUID NOT NULL REFERENCES audit.approval_requests(request_id) ON DELETE CASCADE,
    user_id     UUID NOT NULL REFERENCES identity.users(user_id),
    action      VARCHAR(20) NOT NULL CHECK (action IN ('APPROVE','REJECT','COMMENT')),
    comments    TEXT,
    action_date TIMESTAMPTZ NOT NULL DEFAULT now()
);
