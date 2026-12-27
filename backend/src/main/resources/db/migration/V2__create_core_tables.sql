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
