CREATE TABLE public.app_users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(320) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_app_users_email_not_blank
        CHECK (LENGTH(TRIM(email)) > 0),

    CONSTRAINT chk_app_users_role
        CHECK (role IN ('USER', 'ADMIN'))
);

CREATE INDEX idx_app_users_role
    ON public.app_users (role);
