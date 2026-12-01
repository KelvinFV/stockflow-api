package com.stockflow.order;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderItemResponse(
        UUID productId, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {

    static OrderItemResponse from(CustomerOrderItem item) {
        BigDecimal lineTotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return new OrderItemResponse(item.getProductId(), item.getQuantity(),
                item.getUnitPrice(), lineTotal);
    }
}
