package com.stockflow.order;

import java.math.BigDecimal;
import java.time.LocalDate;

public record OrderPeriodSummary(
        LocalDate from,
        LocalDate to,
        long totalOrders,
        long pendingOrders,
        long confirmedOrders,
        long cancelledOrders,
        BigDecimal confirmedRevenue) {
}
