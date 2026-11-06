package com.ngogia.eshop.cart.dto;

import com.ngogia.eshop.cart.domain.Cart;
import com.ngogia.eshop.cart.domain.CartItem;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CartResponse(
        List<ItemResponse> items,
        int distinctItems,
        int totalQuantity,
        long subtotalAmount,
        String currency,
        long version,
        Instant updatedAt,
        Instant expiresAt
) {
    public static CartResponse from(Cart cart) {
        List<ItemResponse> items = cart.items().values().stream()
                .sorted(Comparator.comparing(CartItem::productName).thenComparing(CartItem::skuCode))
                .map(ItemResponse::from).toList();
        return new CartResponse(items, items.size(), cart.totalQuantity(), cart.subtotal(), cart.currency(),
                cart.version(), cart.updatedAt(), cart.expiresAt());
    }

    public record ItemResponse(
            UUID productId,
            UUID skuId,
            String productName,
            String skuCode,
            Map<String, String> optionValues,
            long unitPrice,
            String currency,
            String imageObjectKey,
            int quantity,
            long lineTotal,
            long catalogVersion
    ) {
        static ItemResponse from(CartItem item) {
            return new ItemResponse(item.productId(), item.skuId(), item.productName(), item.skuCode(),
                    item.optionValues(), item.unitPrice(), item.currency(), item.imageObjectKey(), item.quantity(),
                    item.lineTotal(), item.catalogVersion());
        }
    }
}
