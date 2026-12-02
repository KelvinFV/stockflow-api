package com.stockflow.order;

import java.math.BigDecimal;

public record OrderStatusPeriodAggregate(
        OrderStatus status,
        long orderCount,
        BigDecimal orderValue) {
}
