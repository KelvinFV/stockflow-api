CREATE TABLE app_users (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_app_users_role CHECK (role IN ('ADMIN', 'OPERATOR'))
);

CREATE UNIQUE INDEX uk_app_users_email_lower ON app_users (LOWER(email));
