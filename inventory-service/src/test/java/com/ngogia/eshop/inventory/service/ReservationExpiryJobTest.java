package com.ngogia.eshop.inventory.service;

import com.ngogia.eshop.inventory.domain.ReservationStatus;
import com.ngogia.eshop.inventory.domain.StockReservation;
import com.ngogia.eshop.inventory.repository.StockReservationRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReservationExpiryJobTest {

    @Test
    void releasesExpiredReservationsAndContinuesAfterOneFailure() {
        Instant now = Instant.parse("2026-11-04T12:00:00Z");
        StockReservationRepository repository = mock(StockReservationRepository.class);
        InventoryService service = mock(InventoryService.class);
        StockReservation first = reservation(now, UUID.randomUUID());
        StockReservation second = reservation(now, UUID.randomUUID());
        when(repository.findTop100ByStatusAndExpiresAtBeforeOrderByExpiresAt(
                ReservationStatus.ACTIVE, now)).thenReturn(List.of(first, second));
        doThrow(new RuntimeException("race")).when(service).release(
                eq(first.getOrderId()), eq(first.getSkuId()), eq("reservation-expired"), any());

        new ReservationExpiryJob(repository, service, Clock.fixed(now, ZoneOffset.UTC)).releaseExpired();

        verify(service).release(eq(first.getOrderId()), eq(first.getSkuId()),
                eq("reservation-expired"), any());
        verify(service).release(eq(second.getOrderId()), eq(second.getSkuId()),
                eq("reservation-expired"), any());
    }

    private StockReservation reservation(Instant now, UUID skuId) {
        return new StockReservation(UUID.randomUUID(), UUID.randomUUID(), skuId, 1,
                now.minusSeconds(1), now.minusSeconds(60));
    }
}
