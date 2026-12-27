-- =====================================================================
-- 2. IDENTITY — users, roles, permissions
-- =====================================================================
CREATE TABLE identity.users (
    user_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id     UUID REFERENCES core.schools(school_id),   -- NULL for Super Administrator
    username      VARCHAR(100) NOT NULL UNIQUE,
    email         VARCHAR(150) UNIQUE,
    phone         VARCHAR(30),
    password_hash TEXT NOT NULL,
    is_active     BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_users_phone ON identity.users (phone);

CREATE TABLE identity.roles (
    role_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    school_id   UUID REFERENCES core.schools(school_id),     -- NULL = system role (e.g. Super Administrator)
    role_name   VARCHAR(100) NOT NULL,
    description TEXT,
    UNIQUE NULLS NOT DISTINCT (school_id, role_name)
);

CREATE TABLE identity.permissions (
    permission_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    permission_code VARCHAR(100) NOT NULL UNIQUE,     -- e.g. FINANCE_PAYMENT_REVERSE
    module_name     VARCHAR(50)  NOT NULL,
    description     TEXT
);

CREATE TABLE identity.user_roles (
    user_role_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID NOT NULL REFERENCES identity.users(user_id) ON DELETE CASCADE,
    role_id      UUID NOT NULL REFERENCES identity.roles(role_id),
    UNIQUE (user_id, role_id)
);

CREATE TABLE identity.role_permissions (
    role_permission_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    role_id            UUID NOT NULL REFERENCES identity.roles(role_id) ON DELETE CASCADE,
    permission_id      UUID NOT NULL REFERENCES identity.permissions(permission_id),
    UNIQUE (role_id, permission_id)
);

CREATE TABLE identity.user_sessions (
    session_id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            UUID NOT NULL REFERENCES identity.users(user_id) ON DELETE CASCADE,
    refresh_token_hash TEXT NOT NULL UNIQUE,
    expires_at         TIMESTAMPTZ NOT NULL,
    revoked_at         TIMESTAMPTZ,                  -- ADDED: logout / forced sign-out
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE identity.user_profiles (
    profile_id    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID NOT NULL UNIQUE REFERENCES identity.users(user_id) ON DELETE CASCADE,
    first_name    VARCHAR(100),
    last_name     VARCHAR(100),
    profile_photo TEXT
);
