package com.ngogia.eshop.catalog.command.data;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogOutboxRelayTest {

    private static final Instant NOW = Instant.parse("2026-11-04T08:00:00Z");

    @Test
    void marksEventPublishedAfterKafkaAcknowledgement() {
        CatalogOutboxRepository repository = mock(CatalogOutboxRepository.class);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        CatalogOutboxEvent event = event();
        when(repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                eq(OutboxStatus.PENDING), eq(NOW), any(Pageable.class)
        )).thenReturn(List.of(event));
        when(kafka.send(event.topic(), event.aggregateId().toString(), event.payload()))
                .thenReturn(CompletableFuture.completedFuture(null));

        new CatalogOutboxRelay(repository, kafka, Clock.fixed(NOW, ZoneOffset.UTC)).publishPending();

        assertThat(event.status()).isEqualTo(OutboxStatus.PUBLISHED);
        verify(kafka).send(event.topic(), event.aggregateId().toString(), event.payload());
    }

    @Test
    void schedulesRetryWhenKafkaRejectsMessage() {
        CatalogOutboxRepository repository = mock(CatalogOutboxRepository.class);
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        CatalogOutboxEvent event = event();
        when(repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                eq(OutboxStatus.PENDING), eq(NOW), any(Pageable.class)
        )).thenReturn(List.of(event));
        CompletableFuture<org.springframework.kafka.support.SendResult<String, String>> failed =
                new CompletableFuture<>();
        failed.completeExceptionally(new IllegalStateException("broker unavailable"));
        when(kafka.send(event.topic(), event.aggregateId().toString(), event.payload()))
                .thenReturn(failed);

        new CatalogOutboxRelay(repository, kafka, Clock.fixed(NOW, ZoneOffset.UTC)).publishPending();

        assertThat(event.status()).isEqualTo(OutboxStatus.PENDING);
        assertThat(event.attempts()).isEqualTo(1);
        assertThat(event.availableAt()).isAfter(NOW);
    }

    @Test
    void movesPoisonEventToDeadAfterMaximumAttempts() {
        CatalogOutboxEvent event = event();

        for (int attempt = 0; attempt < 10; attempt++) {
            event.markFailed(NOW, "failure");
        }

        assertThat(event.status()).isEqualTo(OutboxStatus.DEAD);
        assertThat(event.attempts()).isEqualTo(10);
    }

    private static CatalogOutboxEvent event() {
        return new CatalogOutboxEvent(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "catalog.product.created.v1",
                "catalog.events.v1",
                "{\"eventType\":\"catalog.product.created.v1\"}",
                NOW.minusSeconds(1)
        );
    }
}
