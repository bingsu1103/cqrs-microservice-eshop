package com.ngogia.eshop.order.command.model;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record OrderLineSnapshot(
        UUID productId,
        UUID skuId,
        String productName,
        String skuCode,
        Map<String, String> optionValues,
        long unitPrice,
        String currency,
        int quantity
) {
    public OrderLineSnapshot {
        Objects.requireNonNull(productId, "Product id is required");
        Objects.requireNonNull(skuId, "SKU id is required");
        productName = requireText(productName, "Product name");
        skuCode = requireText(skuCode, "SKU code").toUpperCase(java.util.Locale.ROOT);
        optionValues = optionValues == null ? Map.of() : Map.copyOf(optionValues);
        if (unitPrice < 0) throw new IllegalArgumentException("Unit price cannot be negative");
        currency = requireText(currency, "Currency").toUpperCase(java.util.Locale.ROOT);
        if (currency.length() != 3) throw new IllegalArgumentException("Currency must contain exactly 3 characters");
        if (quantity < 1) throw new IllegalArgumentException("Quantity must be positive");
    }

    public long lineTotal() {
        return Math.multiplyExact(unitPrice, quantity);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required");
        return value.strip();
    }
}
