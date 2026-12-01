package com.stockflow.inventory;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record StockChangeRequest(@NotNull @Positive Integer quantity, UUID supplierId) {
}
