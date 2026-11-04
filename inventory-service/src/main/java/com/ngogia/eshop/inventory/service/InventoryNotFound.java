package com.ngogia.eshop.inventory.service;

import java.util.UUID;

public final class InventoryNotFound extends RuntimeException {
    public InventoryNotFound(UUID skuId) {
        super("Inventory item not found for SKU " + skuId);
    }
}
