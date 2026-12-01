CREATE TABLE partners (
    id UUID PRIMARY KEY,
    type VARCHAR(20) NOT NULL,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(254),
    phone VARCHAR(24),
    active BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_partners_type CHECK (type IN ('CUSTOMER', 'SUPPLIER'))
);

CREATE INDEX ix_partners_type_name ON partners (type, LOWER(name));
