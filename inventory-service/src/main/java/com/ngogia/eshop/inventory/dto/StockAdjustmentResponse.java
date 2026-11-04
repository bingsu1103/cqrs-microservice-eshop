package com.ngogia.eshop.inventory.dto;

import java.time.Instant;
import java.util.UUID;

public record StockAdjustmentResponse(
        UUID ledgerId,
        UUID skuId,
        long delta,
        long onHand,
        long reserved,
        long available,
        UUID correlationId,
        Instant occurredAt
) {
}
