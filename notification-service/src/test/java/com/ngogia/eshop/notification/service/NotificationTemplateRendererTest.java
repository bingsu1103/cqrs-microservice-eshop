package com.ngogia.eshop.notification.service;

import com.ngogia.eshop.notification.integration.NotificationEventV1;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationTemplateRendererTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final NotificationTemplateRenderer renderer = new NotificationTemplateRenderer();

    @Test
    void rendersAllVersionedTemplatesAndEscapesHtml() throws Exception {
        var confirmed = renderer.render(event("OrderConfirmed",
                "{\"recipientEmail\":\"User@Example.com\",\"orderNumber\":\"ORD-1\"}"));
        assertThat(confirmed.recipientEmail()).isEqualTo("user@example.com");
        assertThat(confirmed.templateKey()).isEqualTo("order-confirmed");
        assertThat(confirmed.templateVersion()).isEqualTo(1);

        var paid = renderer.render(event("PaymentSucceeded",
                "{\"recipientEmail\":\"u@example.com\",\"orderNumber\":\"ORD-2\","
                        + "\"amount\":120000,\"currency\":\"VND\"}"));
        assertThat(paid.textBody()).contains("120000 VND");

        var cancelled = renderer.render(event("OrderCancelled",
                "{\"recipientEmail\":\"u@example.com\",\"orderNumber\":\"ORD-3\","
                        + "\"reason\":\"bad <item> & retry\"}"));
        assertThat(cancelled.textBody()).contains("bad <item> & retry");
        assertThat(cancelled.htmlBody()).contains("&lt;item&gt; &amp; retry").doesNotContain("bad <item>");
    }

    @Test
    void usesCancellationFallbackAndRejectsUnsupportedOrInvalidData() throws Exception {
        assertThat(renderer.render(event("OrderCancelled",
                "{\"recipientEmail\":\"u@example.com\",\"orderNumber\":\"ORD-3\"}")).textBody())
                .contains("Không có lý do");
        assertThatThrownBy(() -> renderer.render(event("Unknown",
                "{\"recipientEmail\":\"u@example.com\",\"orderNumber\":\"ORD-3\"}")))
                .hasMessageContaining("Unsupported");
        assertThatThrownBy(() -> renderer.render(event("OrderConfirmed",
                "{\"recipientEmail\":\"not-an-email\",\"orderNumber\":\"ORD-3\"}")))
                .hasMessageContaining("recipientEmail");
        assertThatThrownBy(() -> renderer.render(event("OrderConfirmed",
                "{\"recipientEmail\":\"u@example.com\",\"orderNumber\":\"bad newline\\n\"}")))
                .hasMessageContaining("orderNumber");
        assertThatThrownBy(() -> renderer.render(event("PaymentSucceeded",
                "{\"recipientEmail\":\"u@example.com\",\"orderNumber\":\"ORD-2\","
                        + "\"amount\":-1,\"currency\":\"VND\"}")))
                .hasMessageContaining("amount");
        assertThatThrownBy(() -> renderer.render(event("PaymentSucceeded",
                "{\"recipientEmail\":\"u@example.com\",\"orderNumber\":\"ORD-2\","
                        + "\"amount\":1,\"currency\":\"vnd\"}")))
                .hasMessageContaining("currency");
    }

    private NotificationEventV1 event(String type, String data) throws Exception {
        return new NotificationEventV1(UUID.randomUUID(), type, 1, UUID.randomUUID(), UUID.randomUUID(),
                Instant.parse("2026-11-13T08:00:00Z"), mapper.readTree(data));
    }
}
