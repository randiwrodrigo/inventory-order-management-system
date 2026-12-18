package com.inventory.inventory_management.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

public record StockAdjustmentRequest(
        @NotNull Integer adjustment
) {
    @AssertTrue(message = "must not be zero")
    public boolean isAdjustmentNonZero() {
        return adjustment == null || adjustment != 0;
    }
}
