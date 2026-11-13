package com.ngogia.eshop.notification.integration;

import com.ngogia.eshop.notification.service.NotificationIngestionService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class NotificationEventConsumerTest {
    @Test
    void deserializesVersionedEnvelope() throws Exception {
        NotificationIngestionService ingestion = mock(NotificationIngestionService.class);
        NotificationEventConsumer consumer = new NotificationEventConsumer(new ObjectMapper(), ingestion);
        UUID eventId = UUID.randomUUID();
        Instant now = Instant.parse("2026-11-13T08:00:00Z");
        String payload = "{\"eventId\":\"" + eventId + "\",\"eventType\":\"OrderConfirmed\","
                + "\"eventVersion\":1,\"aggregateId\":\"" + UUID.randomUUID() + "\","
                + "\"correlationId\":\"" + UUID.randomUUID() + "\",\"occurredAt\":\"" + now + "\","
                + "\"data\":{\"recipientEmail\":\"u@example.com\",\"orderNumber\":\"ORD-1\"}}";

        consumer.consume(payload);

        var event = org.mockito.ArgumentCaptor.forClass(NotificationEventV1.class);
        verify(ingestion).ingest(event.capture());
        assertThat(event.getValue().eventId()).isEqualTo(eventId);
        assertThat(event.getValue().eventType()).isEqualTo("OrderConfirmed");
    }
}
