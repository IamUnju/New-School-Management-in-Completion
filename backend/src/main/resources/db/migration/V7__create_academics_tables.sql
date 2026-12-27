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
