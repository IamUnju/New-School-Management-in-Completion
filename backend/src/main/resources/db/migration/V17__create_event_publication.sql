-- =====================================================================
-- V17 — Spring Modulith JDBC Event Publication Registry (transactional outbox)
-- Structure matches spring-modulith-events-jdbc 2.x (schemas/v2/schema-postgresql.sql).
-- Schema auto-initialisation is disabled; Flyway owns the structure.
-- =====================================================================
CREATE TABLE public.event_publication (
    id                     UUID NOT NULL,
    listener_id            TEXT NOT NULL,
    event_type             TEXT NOT NULL,
    serialized_event       TEXT NOT NULL,
    publication_date       TIMESTAMP WITH TIME ZONE NOT NULL,
    completion_date        TIMESTAMP WITH TIME ZONE,
    status                 TEXT,
    completion_attempts    INT,
    last_resubmission_date TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (id)
);
CREATE INDEX event_publication_serialized_event_hash_idx ON public.event_publication USING hash (serialized_event);
CREATE INDEX event_publication_by_completion_date_idx ON public.event_publication (completion_date);

CREATE TABLE public.event_publication_archive (
    id                     UUID NOT NULL,
    listener_id            TEXT NOT NULL,
    event_type             TEXT NOT NULL,
    serialized_event       TEXT NOT NULL,
    publication_date       TIMESTAMP WITH TIME ZONE NOT NULL,
    completion_date        TIMESTAMP WITH TIME ZONE,
    status                 TEXT,
    completion_attempts    INT,
    last_resubmission_date TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (id)
);
CREATE INDEX event_publication_archive_serialized_event_hash_idx ON public.event_publication_archive USING hash (serialized_event);
CREATE INDEX event_publication_archive_by_completion_date_idx ON public.event_publication_archive (completion_date);
