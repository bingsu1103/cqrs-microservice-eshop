package com.ngogia.eshop.inventory.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InventoryItemTest {

    private static final Instant NOW = Instant.parse("2026-11-04T12:00:00Z");
    private final UUID skuId = UUID.fromString("00000000-0000-0000-0000-000000000101");

    @Test
    void adjustsReservesReleasesAndConfirmsStock() {
        InventoryItem item = InventoryItem.empty(skuId, NOW);
        item.adjust(10, NOW);
        item.reserve(4, NOW.plusSeconds(1));
        assertThat(item.getOnHand()).isEqualTo(10);
        assertThat(item.getReserved()).isEqualTo(4);
        assertThat(item.available()).isEqualTo(6);

        item.release(1, NOW.plusSeconds(2));
        item.confirm(3, NOW.plusSeconds(3));
        assertThat(item.getOnHand()).isEqualTo(7);
        assertThat(item.getReserved()).isZero();
        assertThat(item.available()).isEqualTo(7);
    }

    @Test
    void protectsInventoryInvariants() {
        InventoryItem item = InventoryItem.empty(skuId, NOW);
        item.adjust(5, NOW);
        item.reserve(4, NOW);

        assertThatThrownBy(() -> item.reserve(2, NOW)).isInstanceOf(InsufficientStock.class);
        assertThatThrownBy(() -> item.adjust(-2, NOW)).isInstanceOf(InventoryRuleViolation.class);
        assertThatThrownBy(() -> item.release(5, NOW)).isInstanceOf(InventoryRuleViolation.class);
        assertThatThrownBy(() -> item.confirm(5, NOW)).isInstanceOf(InventoryRuleViolation.class);
        assertThatThrownBy(() -> item.adjust(0, NOW)).isInstanceOf(InventoryRuleViolation.class);
        assertThatThrownBy(() -> item.reserve(0, NOW)).isInstanceOf(InventoryRuleViolation.class);
    }

    @Test
    void validatesCreationArguments() {
        assertThatIllegalArgumentException().isThrownBy(() -> InventoryItem.empty(null, NOW));
        assertThatIllegalArgumentException().isThrownBy(() -> InventoryItem.empty(skuId, null));
    }
}
