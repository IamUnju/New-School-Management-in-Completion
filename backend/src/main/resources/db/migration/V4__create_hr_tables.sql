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
