-- =====================================================================
-- 14. AUDIT & APPROVALS
-- =====================================================================
CREATE TABLE audit.activity_logs (
    log_id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id   UUID REFERENCES core.schools(school_id),
    user_id     UUID REFERENCES identity.users(user_id),
    action      VARCHAR(30) NOT NULL,                -- CREATE, UPDATE, DELETE, LOGIN, APPROVE, REVERSE, PUBLISH
    module_name VARCHAR(50) NOT NULL,
    entity_type VARCHAR(100),
    entity_id   UUID,
    ip_address  VARCHAR(45),                         -- ADDED
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_activity_entity ON audit.activity_logs (entity_type, entity_id);
CREATE INDEX ix_activity_school_time ON audit.activity_logs (school_id, created_at);

CREATE TABLE audit.record_changes (
    change_id  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    log_id     UUID NOT NULL REFERENCES audit.activity_logs(log_id) ON DELETE CASCADE,
    old_values JSONB,
    new_values JSONB
);

CREATE TABLE audit.approval_workflows (
    workflow_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID NOT NULL REFERENCES core.schools(school_id),
    workflow_name VARCHAR(100) NOT NULL,             -- RESULT_PUBLICATION, PAYMENT_REVERSAL, PAYROLL_APPROVAL, EXPENSE_APPROVAL
    module_name   VARCHAR(50) NOT NULL,
    UNIQUE (school_id, workflow_name)
);

CREATE TABLE audit.approval_steps (
    step_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workflow_id UUID NOT NULL REFERENCES audit.approval_workflows(workflow_id) ON DELETE CASCADE,
    step_number SMALLINT NOT NULL,
    role_id     UUID NOT NULL REFERENCES identity.roles(role_id),
    UNIQUE (workflow_id, step_number)
);

CREATE TABLE audit.approval_requests (
    request_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workflow_id  UUID NOT NULL REFERENCES audit.approval_workflows(workflow_id),
    entity_type  VARCHAR(100) NOT NULL,
    entity_id    UUID NOT NULL,
    current_step SMALLINT NOT NULL DEFAULT 1,        -- ADDED
    status       VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','APPROVED','REJECTED','CANCELLED')),
    requested_by UUID REFERENCES identity.users(user_id),  -- ADDED
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()  -- ADDED
);
CREATE UNIQUE INDEX uq_open_approval ON audit.approval_requests (workflow_id, entity_type, entity_id)
    WHERE status = 'PENDING';

CREATE TABLE audit.approval_actions (
    action_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id  UUID NOT NULL REFERENCES audit.approval_requests(request_id) ON DELETE CASCADE,
    user_id     UUID NOT NULL REFERENCES identity.users(user_id),
    action      VARCHAR(20) NOT NULL CHECK (action IN ('APPROVE','REJECT','COMMENT')),
    comments    TEXT,
    action_date TIMESTAMPTZ NOT NULL DEFAULT now()
);
