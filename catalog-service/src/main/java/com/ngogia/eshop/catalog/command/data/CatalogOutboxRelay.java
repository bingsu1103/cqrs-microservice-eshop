package com.ngogia.eshop.catalog.command.data;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "eshop.outbox.relay.enabled", havingValue = "true")
public class CatalogOutboxRelay {

    private final CatalogOutboxRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Clock clock;

    public CatalogOutboxRelay(
            CatalogOutboxRepository repository,
            KafkaTemplate<String, String> kafkaTemplate,
            Clock clock
    ) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${eshop.outbox.relay.fixed-delay:1000}")
    @Transactional
    public void publishPending() {
        Instant now = Instant.now(clock);
        List<CatalogOutboxEvent> events = repository
                .findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                        OutboxStatus.PENDING, now, PageRequest.of(0, 50)
                );
        for (CatalogOutboxEvent event : events) {
            try {
                kafkaTemplate.send(
                        event.topic(),
                        event.aggregateId().toString(),
                        event.payload()
                ).get(10, TimeUnit.SECONDS);
                event.markPublished(now);
            } catch (Exception exception) {
                event.markFailed(now, rootMessage(exception));
            }
        }
    }

    private static String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current.getMessage();
    }
}
