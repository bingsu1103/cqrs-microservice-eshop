package com.ngogia.eshop.cart.domain;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public record Cart(
        String ownerId,
        Map<UUID, CartItem> items,
        long version,
        Instant updatedAt,
        Instant expiresAt
) {
    public Cart {
        if (ownerId == null || ownerId.isBlank()) throw new CartRuleViolation("Cart owner is required");
        if (version < 0) throw new CartRuleViolation("Cart version cannot be negative");
        if (updatedAt == null || expiresAt == null) throw new CartRuleViolation("Cart timestamps are required");
        items = items == null ? Map.of() : Map.copyOf(items);
    }

    public static Cart empty(String ownerId, Instant now, Instant expiresAt) {
        return new Cart(ownerId, Map.of(), 0, now, expiresAt);
    }

    public Cart put(CartItem item, int maxDistinctItems, int maxQuantityPerItem) {
        CartItem current = items.get(item.skuId());
        int requestedQuantity = current == null
                ? item.quantity()
                : Math.addExact(current.quantity(), item.quantity());
        requireQuantity(requestedQuantity, maxQuantityPerItem);
        if (current == null && items.size() >= maxDistinctItems) {
            throw new CartRuleViolation("Cart cannot contain more than " + maxDistinctItems + " distinct items");
        }
        requireCurrency(item.currency());
        Map<UUID, CartItem> changed = new LinkedHashMap<>(items);
        changed.put(item.skuId(), item.withQuantity(requestedQuantity));
        return new Cart(ownerId, changed, version, updatedAt, expiresAt);
    }

    public Cart setQuantity(UUID skuId, int quantity, int maxQuantityPerItem) {
        requireQuantity(quantity, maxQuantityPerItem);
        CartItem current = item(skuId);
        Map<UUID, CartItem> changed = new LinkedHashMap<>(items);
        changed.put(skuId, current.withQuantity(quantity));
        return new Cart(ownerId, changed, version, updatedAt, expiresAt);
    }

    public Cart remove(UUID skuId) {
        item(skuId);
        Map<UUID, CartItem> changed = new LinkedHashMap<>(items);
        changed.remove(skuId);
        return new Cart(ownerId, changed, version, updatedAt, expiresAt);
    }

    public Cart persisted(Instant now, Instant newExpiresAt) {
        return new Cart(ownerId, items, Math.addExact(version, 1), now, newExpiresAt);
    }

    public int totalQuantity() {
        return items.values().stream().mapToInt(CartItem::quantity).reduce(0, Math::addExact);
    }

    public long subtotal() {
        return items.values().stream().mapToLong(CartItem::lineTotal).reduce(0, Math::addExact);
    }

    public String currency() {
        return items.isEmpty() ? "VND" : items.values().iterator().next().currency();
    }

    private CartItem item(UUID skuId) {
        CartItem item = items.get(skuId);
        if (item == null) throw new CartRuleViolation("Cart item not found for SKU " + skuId);
        return item;
    }

    private void requireCurrency(String candidate) {
        if (!items.isEmpty() && !currency().equals(candidate)) {
            throw new CartRuleViolation("A cart cannot contain multiple currencies");
        }
    }

    private void requireQuantity(int quantity, int maximum) {
        if (quantity < 1 || quantity > maximum) {
            throw new CartRuleViolation("Quantity must be between 1 and " + maximum);
        }
    }
}
