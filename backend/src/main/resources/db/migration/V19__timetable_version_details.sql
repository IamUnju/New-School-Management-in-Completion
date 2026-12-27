-- Timetable versions remember how they were made: the solver's score, lessons it could not place, who
-- published them and when. Added columns only; V11 stays unchanged.
ALTER TABLE timetable.timetable_versions
    ADD COLUMN solver_score       VARCHAR(100),
    ADD COLUMN unassigned_lessons INTEGER NOT NULL DEFAULT 0 CHECK (unassigned_lessons >= 0),
    ADD COLUMN published_at       TIMESTAMPTZ;

CREATE INDEX ix_timetable_entries_version_teacher ON timetable.timetable_entries (version_id, teacher_id);
CREATE INDEX ix_timetable_exceptions_date ON timetable.timetable_exceptions (exception_date);
