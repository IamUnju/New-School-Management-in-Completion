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
