package com.ngogia.eshop.inventory.domain;

import java.util.UUID;

public final class InsufficientStock extends InventoryRuleViolation {
    public InsufficientStock(UUID skuId, long requested, long available) {
        super("Insufficient stock for SKU %s: requested=%d, available=%d".formatted(skuId, requested, available));
    }
}
