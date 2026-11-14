package com.ngogia.eshop.notification.service;

import com.ngogia.eshop.notification.domain.DeliveryStatus;
import com.ngogia.eshop.notification.domain.NotificationDelivery;
import com.ngogia.eshop.notification.repository.NotificationDeliveryRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Clock;
import java.util.Locale;
import java.util.UUID;

@Service
public class NotificationAdminService {
    private final NotificationDeliveryRepository deliveries;
    private final Clock clock;

    public NotificationAdminService(NotificationDeliveryRepository deliveries, Clock clock) {
        this.deliveries = deliveries;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public NotificationPageResponse list(DeliveryStatus status, String search, int page, int size) {
        validatePage(page, size);
        Specification<NotificationDelivery> filter = (root, query, builder) -> builder.conjunction();
        if (status != null) filter = filter.and((root, query, builder) -> builder.equal(root.get("status"), status));
        if (search != null && !search.isBlank()) {
            String like = "%" + search.strip().toLowerCase(Locale.ROOT) + "%";
            filter = filter.and((root, query, builder) -> builder.or(
                    builder.like(builder.lower(root.get("recipientEmail")), like),
                    builder.like(builder.lower(root.get("eventType")), like),
                    builder.like(builder.lower(root.get("subject")), like)));
        }
        var result = deliveries.findAll(filter,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return new NotificationPageResponse(result.stream().map(NotificationAdminResponse::from).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public NotificationAdminResponse get(UUID deliveryId) {
        return NotificationAdminResponse.from(deliveries.findById(deliveryId).orElseThrow(() -> notFound(deliveryId)));
    }

    @Transactional(readOnly = true)
    public NotificationStatsResponse stats() {
        return new NotificationStatsResponse(deliveries.countByStatus(DeliveryStatus.PENDING),
                deliveries.countByStatusAndSentAtAfter(DeliveryStatus.SENT, clock.instant().minusSeconds(86_400)),
                deliveries.countByStatus(DeliveryStatus.DEAD));
    }

    @Transactional
    public NotificationAdminResponse retry(UUID deliveryId) {
        var delivery = deliveries.findByIdForUpdate(deliveryId).orElseThrow(() -> notFound(deliveryId));
        try {
            delivery.retryDead(clock.instant());
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage(), exception);
        }
        return NotificationAdminResponse.from(delivery);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be non-negative and size must be between 1 and 100");
        }
    }

    private ResponseStatusException notFound(UUID id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification delivery not found: " + id);
    }
}
