package com.ngogia.eshop.inventory.repository;

import com.ngogia.eshop.inventory.domain.ReservationStatus;
import com.ngogia.eshop.inventory.domain.StockReservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StockReservationRepository extends JpaRepository<StockReservation, UUID> {
    Optional<StockReservation> findByOrderIdAndSkuId(UUID orderId, UUID skuId);
    List<StockReservation> findAllByOrderId(UUID orderId);
    List<StockReservation> findTop100ByStatusAndExpiresAtBeforeOrderByExpiresAt(
            ReservationStatus status, Instant expiresAt);
}
