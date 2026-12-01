CREATE TABLE categories (
    id UUID PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    active BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE UNIQUE INDEX uk_categories_name_lower
    ON categories (LOWER(name));

CREATE TABLE products (
    id UUID PRIMARY KEY,
    sku VARCHAR(32) NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(1000),
    unit_price NUMERIC(12, 2) NOT NULL,
    active BOOLEAN NOT NULL,
    category_id UUID NOT NULL REFERENCES categories(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_products_unit_price_positive CHECK (unit_price > 0)
);

CREATE UNIQUE INDEX uk_products_sku
    ON products (sku);

CREATE INDEX ix_products_name_lower
    ON products (LOWER(name));

CREATE INDEX ix_products_category_id
    ON products (category_id);
