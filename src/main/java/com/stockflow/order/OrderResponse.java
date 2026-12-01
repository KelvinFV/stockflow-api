package com.stockflow.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        UUID customerId,
        OrderStatus status,
        List<OrderItemResponse> items,
        BigDecimal total,
        Instant createdAt,
        Instant updatedAt) {

    static OrderResponse from(CustomerOrder order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(OrderItemResponse::from).toList();
        BigDecimal total = items.stream().map(OrderItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new OrderResponse(order.getId(), order.getCustomerId(), order.getStatus(),
                items, total, order.getCreatedAt(), order.getUpdatedAt());
    }
}
