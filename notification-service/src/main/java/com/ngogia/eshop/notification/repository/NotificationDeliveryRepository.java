package com.ngogia.eshop.notification.repository;

import com.ngogia.eshop.notification.domain.DeliveryStatus;
import com.ngogia.eshop.notification.domain.NotificationDelivery;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.Optional;

public interface NotificationDeliveryRepository extends JpaRepository<NotificationDelivery, UUID>, JpaSpecificationExecutor<NotificationDelivery> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select delivery from NotificationDelivery delivery where delivery.status = :status "
            + "and delivery.nextAttemptAt <= :now order by delivery.createdAt")
    List<NotificationDelivery> lockDue(DeliveryStatus status, Instant now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select delivery from NotificationDelivery delivery where delivery.eventId = :eventId")
    Optional<NotificationDelivery> findByIdForUpdate(UUID eventId);

    long countByStatus(DeliveryStatus status);
    long countByStatusAndSentAtAfter(DeliveryStatus status, Instant sentAfter);
}
