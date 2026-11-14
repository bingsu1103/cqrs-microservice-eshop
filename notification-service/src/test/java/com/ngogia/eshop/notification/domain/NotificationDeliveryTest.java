package com.ngogia.eshop.notification.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class NotificationDeliveryTest {
    private static final Instant NOW = Instant.parse("2026-11-13T08:00:00Z");

    @Test
    void appliesExponentialRetryThenDeadAndTruncatesError() {
        NotificationDelivery delivery = delivery();
        delivery.markFailed(NOW, "temporary", 3, Duration.ofSeconds(5));
        assertThat(delivery.getAttempts()).isEqualTo(1);
        assertThat(delivery.getNextAttemptAt()).isEqualTo(NOW.plusSeconds(5));
        delivery.markFailed(NOW.plusSeconds(5), "x".repeat(1100), 3, Duration.ofSeconds(5));
        assertThat(delivery.getNextAttemptAt()).isEqualTo(NOW.plusSeconds(15));
        assertThat(delivery.getLastError()).hasSize(1000);
        delivery.markFailed(NOW.plusSeconds(15), null, 3, Duration.ofSeconds(5));
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.DEAD);
        assertThat(delivery.getLastError()).isEqualTo("Unknown delivery error");
    }

    @Test
    void marksSentOnceAndValidatesRetryPolicy() {
        NotificationDelivery sent = delivery();
        sent.markSent(NOW.plusSeconds(1));
        sent.markSent(NOW.plusSeconds(2));
        assertThat(sent.getStatus()).isEqualTo(DeliveryStatus.SENT);
        assertThat(sent.getAttempts()).isEqualTo(1);
        assertThat(sent.getSentAt()).isEqualTo(NOW.plusSeconds(1));

        assertThatThrownBy(() -> delivery().markFailed(NOW, "error", 0, Duration.ofSeconds(1)))
                .hasMessageContaining("policy");
        assertThatThrownBy(() -> new NotificationDelivery(null, "type", rendered(), NOW))
                .hasMessageContaining("required");
        assertThatThrownBy(() -> new RenderedNotification("", "key", 1, "s", "t", "h"))
                .hasMessageContaining("required");
    }

    @Test
    void validatesEveryRenderedNotificationField() {
        assertInvalid(new RenderedNotificationFactory(null, "key", 1, "subject", "text", "html"));
        assertInvalid(new RenderedNotificationFactory("u@example.com", null, 1, "subject", "text", "html"));
        assertInvalid(new RenderedNotificationFactory("u@example.com", "key", 0, "subject", "text", "html"));
        assertInvalid(new RenderedNotificationFactory("u@example.com", "key", 1, null, "text", "html"));
        assertInvalid(new RenderedNotificationFactory("u@example.com", "key", 1, "subject", null, "html"));
        assertInvalid(new RenderedNotificationFactory("u@example.com", "key", 1, "subject", "text", null));
    }

    @Test
    void retriesOnlyDeadDeliveries() {
        NotificationDelivery delivery = delivery();
        assertThatThrownBy(() -> delivery.retryDead(NOW)).hasMessageContaining("dead");
        delivery.markFailed(NOW, "failed", 1, Duration.ofSeconds(1));
        delivery.retryDead(NOW.plusSeconds(1));
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(delivery.getAttempts()).isZero();
        assertThat(delivery.getNextAttemptAt()).isEqualTo(NOW.plusSeconds(1));
    }

    private void assertInvalid(RenderedNotificationFactory values) {
        assertThatThrownBy(() -> new RenderedNotification(values.recipient(), values.key(), values.version(),
                values.subject(), values.text(), values.html())).hasMessageContaining("required");
    }

    private record RenderedNotificationFactory(String recipient, String key, int version,
                                               String subject, String text, String html) {
    }

    public static NotificationDelivery delivery() {
        return new NotificationDelivery(UUID.randomUUID(), "OrderConfirmed", rendered(), NOW);
    }

    public static RenderedNotification rendered() {
        return new RenderedNotification("u@example.com", "order-confirmed", 1,
                "subject", "text", "<p>html</p>");
    }
}
