package com.ngogia.eshop.order.notification;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OrderNotificationOutboxRepository extends JpaRepository<OrderNotificationOutbox, UUID> {
    boolean existsByOrderIdAndEventType(UUID orderId, String eventType);
    List<OrderNotificationOutbox> findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
            NotificationOutboxStatus status, Instant now, Pageable pageable);
}
