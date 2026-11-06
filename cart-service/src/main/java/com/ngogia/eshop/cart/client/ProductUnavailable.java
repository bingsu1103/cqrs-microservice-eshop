package com.ngogia.eshop.cart.client;

import java.util.UUID;

public class ProductUnavailable extends RuntimeException {
    public ProductUnavailable(UUID productId) {
        super("Active product not found: " + productId);
    }
}
