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
