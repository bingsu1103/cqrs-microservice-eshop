package com.ngogia.eshop.inventory.service;

import java.util.UUID;

public final class ReservationNotFound extends RuntimeException {
    public ReservationNotFound(UUID orderId, UUID skuId) {
        super("Reservation not found for order %s and SKU %s".formatted(orderId, skuId));
    }
}
