package com.ngogia.eshop.inventory.repository;

import com.ngogia.eshop.inventory.event.InventoryOutboxEvent;
import com.ngogia.eshop.inventory.event.OutboxStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface InventoryOutboxRepository extends JpaRepository<InventoryOutboxEvent, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<InventoryOutboxEvent> findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
            OutboxStatus status, Instant availableAt, Pageable pageable);
}
