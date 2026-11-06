package com.ngogia.eshop.cart.domain;

import java.util.Map;
import java.util.UUID;

public record CartItem(
        UUID productId,
        UUID skuId,
        String productName,
        String skuCode,
        Map<String, String> optionValues,
        long unitPrice,
        String currency,
        String imageObjectKey,
        int quantity,
        long catalogVersion
) {
    public CartItem {
        if (productId == null || skuId == null) throw new CartRuleViolation("Product and SKU are required");
        if (productName == null || productName.isBlank()) throw new CartRuleViolation("Product name is required");
        if (skuCode == null || skuCode.isBlank()) throw new CartRuleViolation("SKU code is required");
        if (unitPrice < 0) throw new CartRuleViolation("Unit price cannot be negative");
        if (currency == null || currency.isBlank()) throw new CartRuleViolation("Currency is required");
        if (quantity < 1) throw new CartRuleViolation("Quantity must be positive");
        optionValues = optionValues == null ? Map.of() : Map.copyOf(optionValues);
        productName = productName.strip();
        skuCode = skuCode.strip();
        currency = currency.strip().toUpperCase(java.util.Locale.ROOT);
    }

    public CartItem withQuantity(int newQuantity) {
        return new CartItem(productId, skuId, productName, skuCode, optionValues, unitPrice,
                currency, imageObjectKey, newQuantity, catalogVersion);
    }

    public long lineTotal() {
        return Math.multiplyExact(unitPrice, quantity);
    }
}
