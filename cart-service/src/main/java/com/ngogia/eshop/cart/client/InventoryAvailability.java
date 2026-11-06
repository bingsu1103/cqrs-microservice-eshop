package com.ngogia.eshop.cart.client;

import java.util.UUID;

public record InventoryAvailability(UUID skuId, long onHand, long reserved, long available) {
}
