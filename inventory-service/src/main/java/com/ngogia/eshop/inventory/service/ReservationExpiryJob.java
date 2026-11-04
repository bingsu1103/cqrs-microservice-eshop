package com.ngogia.eshop.inventory.service;

import com.ngogia.eshop.inventory.domain.ReservationStatus;
import com.ngogia.eshop.inventory.repository.StockReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.UUID;

@Component
public class ReservationExpiryJob {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReservationExpiryJob.class);

    private final StockReservationRepository reservations;
    private final InventoryService inventoryService;
    private final Clock clock;

    public ReservationExpiryJob(StockReservationRepository reservations,
                                InventoryService inventoryService, Clock clock) {
        this.reservations = reservations;
        this.inventoryService = inventoryService;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${eshop.inventory.expiry-fixed-delay:60000}")
    public void releaseExpired() {
        var expired = reservations.findTop100ByStatusAndExpiresAtBeforeOrderByExpiresAt(
                ReservationStatus.ACTIVE, clock.instant());
        for (var reservation : expired) {
            try {
                inventoryService.release(reservation.getOrderId(), reservation.getSkuId(),
                        "reservation-expired", new RequestMetadata("inventory-expiry-job", UUID.randomUUID()));
            } catch (RuntimeException exception) {
                LOGGER.warn("Could not release expired reservation {}", reservation.getId(), exception);
            }
        }
    }
}
