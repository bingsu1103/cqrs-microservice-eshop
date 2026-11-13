package com.ngogia.eshop.notification.service;

import com.ngogia.eshop.notification.domain.NotificationDelivery;
import com.ngogia.eshop.notification.integration.NotificationEventV1;
import com.ngogia.eshop.notification.repository.NotificationDeliveryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Set;

@Service
public class NotificationIngestionService {
    private static final Set<String> SUPPORTED_EVENTS = Set.of(
            "OrderConfirmed", "PaymentSucceeded", "OrderCancelled");
    private final NotificationDeliveryRepository deliveries;
    private final NotificationTemplateRenderer renderer;
    private final Clock clock;

    public NotificationIngestionService(NotificationDeliveryRepository deliveries,
                                        NotificationTemplateRenderer renderer, Clock clock) {
        this.deliveries = deliveries;
        this.renderer = renderer;
        this.clock = clock;
    }

    @Transactional
    public void ingest(NotificationEventV1 event) {
        validate(event);
        if (!SUPPORTED_EVENTS.contains(event.eventType())) return;
        if (deliveries.existsById(event.eventId())) return;
        deliveries.save(new NotificationDelivery(event.eventId(), event.eventType(), renderer.render(event),
                clock.instant()));
    }

    private static void validate(NotificationEventV1 event) {
        if (event == null || event.eventId() == null || event.eventType() == null || event.eventType().isBlank()
                || event.eventVersion() != 1 || event.aggregateId() == null || event.correlationId() == null
                || event.occurredAt() == null || event.data() == null) {
            throw new IllegalArgumentException("Invalid notification event envelope");
        }
    }
}
