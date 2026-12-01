package com.stockflow.inventory;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record StockExitRequest(@NotNull @Positive Integer quantity) {
}
