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
