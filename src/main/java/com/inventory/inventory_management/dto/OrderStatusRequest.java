package com.inventory.inventory_management.dto;

import com.inventory.inventory_management.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record OrderStatusRequest(
        @NotNull OrderStatus status
) {
}
