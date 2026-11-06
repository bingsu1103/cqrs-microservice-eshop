package com.ngogia.eshop.order.command.data;

import java.util.UUID;

public final class DuplicateCheckout extends RuntimeException {
    private final UUID existingOrderId;

    public DuplicateCheckout(UUID existingOrderId) {
        super("Checkout already created order " + existingOrderId);
        this.existingOrderId = existingOrderId;
    }

    public UUID existingOrderId() { return existingOrderId; }
}
