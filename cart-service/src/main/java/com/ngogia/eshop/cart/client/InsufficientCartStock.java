package com.ngogia.eshop.cart.client;

import java.util.UUID;

public class InsufficientCartStock extends RuntimeException {
    public InsufficientCartStock(UUID skuId, int requested, long available) {
        super("Insufficient stock for SKU %s: requested %d, available %d"
                .formatted(skuId, requested, available));
    }
}
