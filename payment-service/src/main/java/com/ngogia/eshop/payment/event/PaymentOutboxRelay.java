package com.ngogia.eshop.payment.event;

import com.ngogia.eshop.payment.repository.PaymentOutboxRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "eshop.payment.outbox-relay-enabled", havingValue = "true")
public class PaymentOutboxRelay {
    private final PaymentOutboxRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Clock clock;

    public PaymentOutboxRelay(PaymentOutboxRepository repository, KafkaTemplate<String, String> kafkaTemplate,
                              Clock clock) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${eshop.payment.outbox-fixed-delay:1000}")
    @Transactional
    public void publishPending() {
        Instant now = clock.instant();
        var events = repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                OutboxStatus.PENDING, now, PageRequest.of(0, 50));
        for (PaymentOutboxEvent event : events) {
            try {
                kafkaTemplate.send(event.getTopic(), event.getAggregateId().toString(), event.getPayload())
                        .get(10, TimeUnit.SECONDS);
                event.markPublished(now);
            } catch (Exception exception) {
                Throwable root = exception;
                while (root.getCause() != null) root = root.getCause();
                event.markFailed(now, root.getMessage());
            }
        }
    }
}
