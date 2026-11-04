package com.ngogia.eshop.inventory.dto;

import com.ngogia.eshop.inventory.domain.LedgerOperation;

import java.time.Instant;
import java.util.UUID;

public record StockLedgerResponse(
        UUID ledgerId,
        UUID skuId,
        UUID reservationId,
        LedgerOperation operation,
        long deltaOnHand,
        long deltaReserved,
        long onHandAfter,
        long reservedAfter,
        String reason,
        String actorId,
        UUID correlationId,
        Instant occurredAt
) {
}
