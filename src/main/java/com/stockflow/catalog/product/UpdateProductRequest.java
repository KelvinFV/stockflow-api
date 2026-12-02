package com.stockflow.catalog.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

public record UpdateProductRequest(
        @NotBlank @Size(max = 32) String sku,
        @NotBlank @Size(max = 120) String name,
        @Size(max = 1000) String description,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal unitPrice,
        @NotNull UUID categoryId,
        @PositiveOrZero Integer minimumStock) {

    public UpdateProductRequest(
            String sku, String name, String description, BigDecimal unitPrice, UUID categoryId) {
        this(sku, name, description, unitPrice, categoryId, 0);
    }
}
