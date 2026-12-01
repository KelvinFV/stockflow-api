CREATE TABLE inventory_balances (
    product_id UUID PRIMARY KEY REFERENCES products(id),
    quantity INTEGER NOT NULL DEFAULT 0,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_inventory_balances_quantity CHECK (quantity >= 0)
);

CREATE TABLE stock_movements (
    id UUID PRIMARY KEY,
    product_id UUID NOT NULL REFERENCES products(id),
    type VARCHAR(20) NOT NULL,
    quantity INTEGER NOT NULL,
    supplier_id UUID REFERENCES partners(id),
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_stock_movements_type CHECK (type IN ('MANUAL_ENTRY', 'MANUAL_EXIT')),
    CONSTRAINT ck_stock_movements_quantity CHECK (quantity > 0),
    CONSTRAINT ck_stock_movements_supplier_entry CHECK (
        supplier_id IS NULL OR type = 'MANUAL_ENTRY'
    )
);

CREATE INDEX ix_stock_movements_product_time
    ON stock_movements (product_id, occurred_at DESC);
