package com.stockflow.inventory;

import java.util.UUID;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface InventoryBalanceRepository extends JpaRepository<InventoryBalance, UUID> {

    @Query("""
            select new com.stockflow.inventory.LowStockProductResponse(
                p.id, p.sku, p.name, p.category.name,
                coalesce(b.quantity, 0), p.minimumStock)
            from Product p
            left join InventoryBalance b on b.productId = p.id
            where p.active = true and coalesce(b.quantity, 0) <= p.minimumStock
            order by p.name
            """)
    List<LowStockProductResponse> findLowStockProducts();
}
