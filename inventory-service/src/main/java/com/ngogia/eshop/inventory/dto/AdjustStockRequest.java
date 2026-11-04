package com.ngogia.eshop.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AdjustStockRequest(
        @NotNull UUID skuId,
        @NotNull Long delta,
        @NotBlank @Size(max = 500) String reason
) {
}
