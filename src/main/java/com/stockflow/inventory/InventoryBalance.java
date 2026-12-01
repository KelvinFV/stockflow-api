package com.stockflow.inventory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_balances")
public class InventoryBalance {

    @Id
    @Column(name = "product_id")
    private UUID productId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InventoryBalance() {
    }

    public InventoryBalance(UUID productId) {
        this.productId = productId;
        this.quantity = 0;
        this.updatedAt = Instant.now();
    }

    public void add(int amount) { quantity = Math.addExact(quantity, amount); }

    public void subtract(int amount) { quantity -= amount; }

    @PrePersist
    @PreUpdate
    void onChange() { updatedAt = Instant.now(); }

    public UUID getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public Instant getUpdatedAt() { return updatedAt; }
}
