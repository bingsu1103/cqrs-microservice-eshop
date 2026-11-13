package com.ngogia.eshop.notification.service;

import com.ngogia.eshop.notification.domain.DeliveryStatus;
import com.ngogia.eshop.notification.domain.NotificationDelivery;
import com.ngogia.eshop.notification.domain.RenderedNotification;
import com.ngogia.eshop.notification.repository.NotificationDeliveryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationDeliveryWorkerTest {
    private static final Instant NOW = Instant.parse("2026-11-13T08:00:00Z");
    private final NotificationDeliveryRepository repository = mock(NotificationDeliveryRepository.class);
    private final EmailSender sender = mock(EmailSender.class);
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);

    @Test
    void marksSuccessfulDeliverySent() {
        NotificationDelivery delivery = delivery();
        when(repository.lockDue(eq(DeliveryStatus.PENDING), eq(NOW), any())).thenReturn(List.of(delivery));

        worker(3).deliverDue();

        verify(sender).send(delivery);
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.SENT);
        verify(kafka, never()).send(any(), any(), any());
    }

    @Test
    void schedulesRetryAndPublishesDltAfterTerminalFailure() {
        NotificationDelivery retry = delivery();
        doThrow(new NotificationDeliveryException("wrapper", new IllegalStateException("smtp down")))
                .when(sender).send(retry);
        when(repository.lockDue(eq(DeliveryStatus.PENDING), eq(NOW), any())).thenReturn(List.of(retry));
        worker(3).deliverDue();
        assertThat(retry.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(retry.getLastError()).isEqualTo("smtp down");
        assertThat(retry.getNextAttemptAt()).isEqualTo(NOW.plusSeconds(5));

        NotificationDelivery dead = delivery();
        doThrow(new IllegalStateException("permanent")).when(sender).send(dead);
        when(repository.lockDue(eq(DeliveryStatus.PENDING), eq(NOW), any())).thenReturn(List.of(dead));
        when(kafka.send(eq("notification.dlt"), eq(dead.getEventId().toString()), any()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
        worker(1).deliverDue();
        assertThat(dead.getStatus()).isEqualTo(DeliveryStatus.DEAD);
        verify(kafka).send(eq("notification.dlt"), eq(dead.getEventId().toString()), any());
    }

    private NotificationDeliveryWorker worker(int maxAttempts) {
        return new NotificationDeliveryWorker(repository, sender, kafka, new ObjectMapper(),
                Clock.fixed(NOW, ZoneOffset.UTC), maxAttempts, Duration.ofSeconds(5), "notification.dlt");
    }

    private NotificationDelivery delivery() {
        return new NotificationDelivery(UUID.randomUUID(), "OrderConfirmed",
                new RenderedNotification("u@example.com", "order-confirmed", 1,
                        "subject", "text", "<p>html</p>"), NOW);
    }
}
