package com.ngogia.eshop.catalog.command.data;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface CatalogOutboxRepository extends JpaRepository<CatalogOutboxEvent, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<CatalogOutboxEvent> findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
            OutboxStatus status,
            Instant availableAt,
            Pageable pageable
    );
}
