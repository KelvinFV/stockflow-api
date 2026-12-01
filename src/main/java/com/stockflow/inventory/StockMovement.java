package com.stockflow.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_movements")
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private MovementType type;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(name = "supplier_id", updatable = false)
    private UUID supplierId;

    @Column(name = "order_id", updatable = false)
    private UUID orderId;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected StockMovement() {
    }

    public StockMovement(UUID productId, MovementType type, int quantity, UUID supplierId) {
        this(productId, type, quantity, supplierId, null);
    }

    public StockMovement(
            UUID productId, MovementType type, int quantity, UUID supplierId, UUID orderId) {
        this.productId = productId;
        this.type = type;
        this.quantity = quantity;
        this.supplierId = supplierId;
        this.orderId = orderId;
        this.occurredAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public MovementType getType() { return type; }
    public int getQuantity() { return quantity; }
    public UUID getSupplierId() { return supplierId; }
    public UUID getOrderId() { return orderId; }
    public Instant getOccurredAt() { return occurredAt; }
}
