ALTER TABLE products
    ADD COLUMN minimum_stock INTEGER NOT NULL DEFAULT 0;

ALTER TABLE products
    ADD CONSTRAINT ck_products_minimum_stock CHECK (minimum_stock >= 0);
