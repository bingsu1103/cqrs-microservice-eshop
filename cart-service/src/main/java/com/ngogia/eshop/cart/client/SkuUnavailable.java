package com.ngogia.eshop.cart.client;

import java.util.UUID;

public class SkuUnavailable extends RuntimeException {
    public SkuUnavailable(UUID skuId) {
        super("SKU is not available for this product: " + skuId);
    }
}
