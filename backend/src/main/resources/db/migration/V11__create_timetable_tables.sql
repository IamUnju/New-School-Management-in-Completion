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
