CREATE TABLE orders (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL REFERENCES partners(id),
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_orders_status CHECK (status IN ('PENDING', 'CONFIRMED', 'CANCELLED'))
);

CREATE INDEX ix_orders_customer_created ON orders (customer_id, created_at DESC);

CREATE TABLE order_items (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL REFERENCES orders(id),
    product_id UUID NOT NULL REFERENCES products(id),
    quantity INTEGER NOT NULL,
    unit_price NUMERIC(12, 2) NOT NULL,
    CONSTRAINT ck_order_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_order_items_unit_price CHECK (unit_price > 0),
    CONSTRAINT uk_order_items_order_product UNIQUE (order_id, product_id)
);

CREATE INDEX ix_order_items_product_id ON order_items (product_id);

ALTER TABLE stock_movements
    DROP CONSTRAINT ck_stock_movements_type,
    ADD COLUMN order_id UUID REFERENCES orders(id),
    ADD CONSTRAINT ck_stock_movements_type
        CHECK (type IN ('MANUAL_ENTRY', 'MANUAL_EXIT', 'SALE', 'CANCELLATION_RETURN')),
    ADD CONSTRAINT ck_stock_movements_order_link CHECK (
        (type IN ('SALE', 'CANCELLATION_RETURN') AND order_id IS NOT NULL)
        OR (type IN ('MANUAL_ENTRY', 'MANUAL_EXIT') AND order_id IS NULL)
    );

CREATE INDEX ix_stock_movements_order_id ON stock_movements (order_id);
