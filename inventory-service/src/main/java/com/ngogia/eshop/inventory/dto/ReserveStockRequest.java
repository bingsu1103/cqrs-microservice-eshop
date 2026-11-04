package com.ngogia.eshop.inventory.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

public record ReserveStockRequest(
        @NotNull UUID orderId,
        @NotNull UUID skuId,
        @Positive long quantity
) {
}
