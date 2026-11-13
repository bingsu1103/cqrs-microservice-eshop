package com.ngogia.eshop.notification.service;

import com.ngogia.eshop.notification.domain.DeliveryStatus;
import com.ngogia.eshop.notification.domain.NotificationDelivery;
import com.ngogia.eshop.notification.repository.NotificationDeliveryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "eshop.notification.worker-enabled", havingValue = "true")
public class NotificationDeliveryWorker {
    private final NotificationDeliveryRepository deliveries;
    private final EmailSender sender;
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final int maxAttempts;
    private final Duration baseDelay;
    private final String deadLetterTopic;

    public NotificationDeliveryWorker(NotificationDeliveryRepository deliveries, EmailSender sender,
                                      KafkaTemplate<String, String> kafka, ObjectMapper mapper, Clock clock,
                                      @Value("${eshop.notification.max-attempts:5}") int maxAttempts,
                                      @Value("${eshop.notification.retry-base-delay:PT5S}") Duration baseDelay,
                                      @Value("${eshop.notification.dead-letter-topic:eshop.notification.dlt.v1}")
                                      String deadLetterTopic) {
        this.deliveries = deliveries;
        this.sender = sender;
        this.kafka = kafka;
        this.mapper = mapper;
        this.clock = clock;
        this.maxAttempts = maxAttempts;
        this.baseDelay = baseDelay;
        this.deadLetterTopic = deadLetterTopic;
    }

    @Scheduled(fixedDelayString = "${eshop.notification.worker-fixed-delay:1000}")
    @Transactional
    public void deliverDue() {
        Instant now = clock.instant();
        var due = deliveries.lockDue(DeliveryStatus.PENDING, now, PageRequest.of(0, 25));
        for (NotificationDelivery delivery : due) {
            try {
                sender.send(delivery);
                delivery.markSent(now);
            } catch (RuntimeException exception) {
                delivery.markFailed(now, rootMessage(exception), maxAttempts, baseDelay);
                if (delivery.getStatus() == DeliveryStatus.DEAD) publishDeadLetter(delivery, now);
            }
        }
    }

    private void publishDeadLetter(NotificationDelivery delivery, Instant failedAt) {
        try {
            String payload = mapper.writeValueAsString(Map.of(
                    "eventId", delivery.getEventId(),
                    "eventType", delivery.getEventType(),
                    "attempts", delivery.getAttempts(),
                    "lastError", delivery.getLastError(),
                    "failedAt", failedAt));
            kafka.send(deadLetterTopic, delivery.getEventId().toString(), payload).get(10, TimeUnit.SECONDS);
        } catch (Exception exception) {
            throw new NotificationDeliveryException("Could not publish notification DLT event", exception);
        }
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) current = current.getCause();
        return current.getMessage();
    }
}
