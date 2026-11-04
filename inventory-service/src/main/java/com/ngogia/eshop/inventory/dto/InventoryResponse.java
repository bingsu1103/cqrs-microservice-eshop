package com.ngogia.eshop.inventory.dto;

import java.time.Instant;
import java.util.UUID;

public record InventoryResponse(
        UUID skuId,
        long onHand,
        long reserved,
        long available,
        long version,
        Instant updatedAt
) {
}
