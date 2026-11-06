package com.ngogia.eshop.cart.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CartValidationResponse(
        boolean valid,
        CartResponse cart,
        List<ValidationIssue> issues,
        Instant validatedAt
) {
    public record ValidationIssue(UUID productId, UUID skuId, IssueCode code, String detail) {
    }

    public enum IssueCode {
        EMPTY_CART,
        PRODUCT_UNAVAILABLE,
        SKU_UNAVAILABLE,
        PRICE_CHANGED,
        INSUFFICIENT_STOCK,
        DOWNSTREAM_UNAVAILABLE
    }
}
