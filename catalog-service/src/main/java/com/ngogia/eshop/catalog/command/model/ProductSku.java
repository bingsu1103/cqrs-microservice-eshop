package com.ngogia.eshop.catalog.command.model;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record ProductSku(
        UUID skuId,
        String code,
        Map<String, String> optionValues,
        long priceAmount,
        String currency
) {
    public ProductSku {
        Objects.requireNonNull(skuId, "SKU id is required");
        code = requireText(code, "SKU code").toUpperCase();
        optionValues = optionValues == null ? Map.of() : Map.copyOf(optionValues);
        if (priceAmount < 0) {
            throw new IllegalArgumentException("SKU price must not be negative");
        }
        currency = requireText(currency, "Currency").toUpperCase();
        if (currency.length() != 3) {
            throw new IllegalArgumentException("Currency must contain exactly 3 characters");
        }
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.trim();
    }
}
