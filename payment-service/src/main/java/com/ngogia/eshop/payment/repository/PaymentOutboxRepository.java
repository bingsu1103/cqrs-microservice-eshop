package com.ngogia.eshop.payment.repository;

import com.ngogia.eshop.payment.event.OutboxStatus;
import com.ngogia.eshop.payment.event.PaymentOutboxEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PaymentOutboxRepository extends JpaRepository<PaymentOutboxEvent, UUID> {
    List<PaymentOutboxEvent> findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
            OutboxStatus status, Instant now, Pageable pageable);
}
