package com.ngogia.eshop.inventory.dto;

import com.ngogia.eshop.inventory.domain.ReservationStatus;

import java.time.Instant;
import java.util.UUID;

public record ReservationResponse(
        UUID reservationId,
        UUID orderId,
        UUID skuId,
        long quantity,
        ReservationStatus status,
        Instant expiresAt,
        long onHand,
        long reserved,
        long available,
        Instant updatedAt
) {
}
