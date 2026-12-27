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
