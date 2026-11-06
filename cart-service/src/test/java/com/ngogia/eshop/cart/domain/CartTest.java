package com.ngogia.eshop.cart.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CartTest {
    private static final UUID PRODUCT = UUID.randomUUID();
    private static final UUID SKU = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void addsSameSkuByIncreasingQuantityAndComputesTotals() {
        Cart cart = Cart.empty("user-1", NOW, NOW.plusSeconds(60))
                .put(item(2, 150_000, "VND"), 50, 99)
                .put(item(3, 150_000, "VND"), 50, 99);

        assertThat(cart.items()).hasSize(1);
        assertThat(cart.items().get(SKU).quantity()).isEqualTo(5);
        assertThat(cart.totalQuantity()).isEqualTo(5);
        assertThat(cart.subtotal()).isEqualTo(750_000);
    }

    @Test
    void rejectsQuantityLimitAndMixedCurrencies() {
        Cart cart = Cart.empty("user-1", NOW, NOW.plusSeconds(60))
                .put(item(99, 1, "VND"), 50, 99);

        assertThatThrownBy(() -> cart.put(item(1, 1, "VND"), 50, 99))
                .isInstanceOf(CartRuleViolation.class)
                .hasMessageContaining("between 1 and 99");

        Cart oneItem = Cart.empty("user-1", NOW, NOW.plusSeconds(60))
                .put(item(1, 1, "VND"), 50, 99);
        CartItem usd = new CartItem(UUID.randomUUID(), UUID.randomUUID(), "Mouse", "M-2",
                Map.of(), 1, "USD", null, 1, 1);
        assertThatThrownBy(() -> oneItem.put(usd, 50, 99))
                .isInstanceOf(CartRuleViolation.class)
                .hasMessageContaining("multiple currencies");
    }

    @Test
    void updateRemoveAndPersistAreImmutable() {
        Cart original = Cart.empty("user-1", NOW, NOW.plusSeconds(60)).put(item(1, 5, "VND"), 50, 99);
        Cart updated = original.setQuantity(SKU, 4, 99);
        Cart persisted = updated.persisted(NOW.plusSeconds(1), NOW.plusSeconds(61));

        assertThat(original.items().get(SKU).quantity()).isEqualTo(1);
        assertThat(updated.items().get(SKU).quantity()).isEqualTo(4);
        assertThat(persisted.version()).isEqualTo(1);
        assertThat(persisted.remove(SKU).items()).isEmpty();
        assertThatThrownBy(() -> original.remove(UUID.randomUUID()))
                .isInstanceOf(CartRuleViolation.class);
    }

    @Test
    void validatesItemAndCartConstructionBoundaries() {
        assertThatThrownBy(() -> new CartItem(null, SKU, "Name", "SKU", Map.of(), 1, "VND", null, 1, 1))
                .isInstanceOf(CartRuleViolation.class);
        assertThatThrownBy(() -> new CartItem(PRODUCT, SKU, " ", "SKU", Map.of(), 1, "VND", null, 1, 1))
                .isInstanceOf(CartRuleViolation.class);
        assertThatThrownBy(() -> new CartItem(PRODUCT, SKU, "Name", " ", Map.of(), 1, "VND", null, 1, 1))
                .isInstanceOf(CartRuleViolation.class);
        assertThatThrownBy(() -> new CartItem(PRODUCT, SKU, "Name", "SKU", Map.of(), -1, "VND", null, 1, 1))
                .isInstanceOf(CartRuleViolation.class);
        assertThatThrownBy(() -> new CartItem(PRODUCT, SKU, "Name", "SKU", Map.of(), 1, " ", null, 1, 1))
                .isInstanceOf(CartRuleViolation.class);
        assertThatThrownBy(() -> new CartItem(PRODUCT, SKU, "Name", "SKU", Map.of(), 1, "VND", null, 0, 1))
                .isInstanceOf(CartRuleViolation.class);

        CartItem normalized = new CartItem(PRODUCT, SKU, " Name ", " SKU ", null, 1, "vnd", null, 1, 1);
        assertThat(normalized.productName()).isEqualTo("Name");
        assertThat(normalized.skuCode()).isEqualTo("SKU");
        assertThat(normalized.currency()).isEqualTo("VND");
        assertThat(normalized.optionValues()).isEmpty();

        assertThatThrownBy(() -> new Cart(" ", Map.of(), 0, NOW, NOW)).isInstanceOf(CartRuleViolation.class);
        assertThatThrownBy(() -> new Cart("owner", Map.of(), -1, NOW, NOW)).isInstanceOf(CartRuleViolation.class);
        assertThatThrownBy(() -> new Cart("owner", Map.of(), 0, null, NOW)).isInstanceOf(CartRuleViolation.class);
    }

    private CartItem item(int quantity, long price, String currency) {
        return new CartItem(PRODUCT, SKU, "Keyboard", "KB-1", Map.of("switch", "brown"),
                price, currency, "products/keyboard.webp", quantity, 1);
    }
}
