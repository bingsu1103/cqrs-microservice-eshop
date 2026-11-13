package com.ngogia.eshop.order.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "eshop.notification.relay.enabled", havingValue = "true")
public class OrderNotificationOutboxRelay {
    private final OrderNotificationOutboxRepository repository;
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final String topic;

    public OrderNotificationOutboxRelay(OrderNotificationOutboxRepository repository,
                                        KafkaTemplate<String, String> kafka, ObjectMapper mapper, Clock clock,
                                        @Value("${eshop.notification.relay.topic}") String topic) {
        this.repository = repository;
        this.kafka = kafka;
        this.mapper = mapper;
        this.clock = clock;
        this.topic = topic;
    }

    @Scheduled(fixedDelayString = "${eshop.notification.relay.fixed-delay:1000}")
    @Transactional
    public void publishPending() {
        Instant now = clock.instant();
        var events = repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                NotificationOutboxStatus.PENDING, now, PageRequest.of(0, 50));
        for (OrderNotificationOutbox event : events) {
            try {
                var envelope = new OrderNotificationEventV1(event.getId(), event.getEventType(), 1,
                        event.getOrderId(), event.getOrderId(), event.getCreatedAt(),
                        mapper.readValue(event.getPayload(), MapType.VALUE));
                kafka.send(topic, event.getOrderId().toString(), mapper.writeValueAsString(envelope))
                        .get(10, TimeUnit.SECONDS);
                event.markPublished(now);
            } catch (Exception exception) {
                event.markFailed(now, rootMessage(exception));
            }
        }
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) current = current.getCause();
        return current.getMessage();
    }

    private static final class MapType {
        private static final tools.jackson.core.type.TypeReference<java.util.Map<String, Object>> VALUE =
                new tools.jackson.core.type.TypeReference<>() {};
    }
}
