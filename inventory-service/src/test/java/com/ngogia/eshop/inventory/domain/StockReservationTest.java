package com.ngogia.eshop.inventory.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockReservationTest {

    private static final Instant NOW = Instant.parse("2026-11-04T12:00:00Z");

    @Test
    void transitionsAreIdempotent() {
        StockReservation released = reservation();
        released.release(NOW.plusSeconds(1));
        released.release(NOW.plusSeconds(2));
        assertThat(released.getStatus()).isEqualTo(ReservationStatus.RELEASED);

        StockReservation confirmed = reservation();
        confirmed.confirm(NOW.plusSeconds(1));
        confirmed.confirm(NOW.plusSeconds(2));
        assertThat(confirmed.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    void rejectsInvalidTransitionsAndQuantity() {
        StockReservation released = reservation();
        released.release(NOW);
        assertThatThrownBy(() -> released.confirm(NOW)).isInstanceOf(InventoryRuleViolation.class);

        StockReservation confirmed = reservation();
        confirmed.confirm(NOW);
        assertThatThrownBy(() -> confirmed.release(NOW)).isInstanceOf(InventoryRuleViolation.class);

        assertThatThrownBy(() -> new StockReservation(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), 0, NOW.plusSeconds(60), NOW)).isInstanceOf(InventoryRuleViolation.class);
        assertThatIllegalArgumentException().isThrownBy(() -> new StockReservation(null, UUID.randomUUID(),
                UUID.randomUUID(), 1, NOW.plusSeconds(60), NOW));
    }

    @Test
    void matchesOnlyOriginalQuantity() {
        StockReservation reservation = reservation();
        assertThat(reservation.matches(2)).isTrue();
        assertThat(reservation.matches(3)).isFalse();
    }

    private StockReservation reservation() {
        return new StockReservation(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                2, NOW.plusSeconds(900), NOW);
    }
}
