package com.ngogia.eshop.notification.service;

import com.ngogia.eshop.notification.domain.NotificationDelivery;
import com.ngogia.eshop.notification.domain.RenderedNotification;
import com.ngogia.eshop.notification.integration.NotificationEventV1;
import com.ngogia.eshop.notification.repository.NotificationDeliveryRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationIngestionServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-13T08:00:00Z");
    private final NotificationDeliveryRepository repository = mock(NotificationDeliveryRepository.class);
    private final NotificationTemplateRenderer renderer = mock(NotificationTemplateRenderer.class);
    private final NotificationIngestionService service = new NotificationIngestionService(
            repository, renderer, Clock.fixed(NOW, ZoneOffset.UTC));
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void rendersAndPersistsNewEventButIgnoresReplay() throws Exception {
        NotificationEventV1 event = event();
        var rendered = new RenderedNotification("u@example.com", "order-confirmed", 1,
                "subject", "text", "<p>html</p>");
        when(renderer.render(event)).thenReturn(rendered);

        service.ingest(event);

        var delivery = org.mockito.ArgumentCaptor.forClass(NotificationDelivery.class);
        verify(repository).save(delivery.capture());
        assertThat(delivery.getValue().getEventId()).isEqualTo(event.eventId());
        assertThat(delivery.getValue().getNextAttemptAt()).isEqualTo(NOW);

        when(repository.existsById(event.eventId())).thenReturn(true);
        service.ingest(event);
        verify(renderer).render(event);
    }

    @Test
    void rejectsInvalidEnvelopeBeforeRendering() throws Exception {
        NotificationEventV1 invalid = new NotificationEventV1(null, "OrderConfirmed", 1,
                UUID.randomUUID(), UUID.randomUUID(), NOW, mapper.readTree("{}"));
        assertThatThrownBy(() -> service.ingest(invalid)).hasMessageContaining("Invalid");
        assertThatThrownBy(() -> service.ingest(null)).hasMessageContaining("Invalid");
        verify(renderer, never()).render(any());
    }

    @Test
    void rejectsUnsupportedEnvelopeVersionsAndMissingFields() throws Exception {
        var data = mapper.readTree("{}");
        UUID id = UUID.randomUUID();
        UUID aggregate = UUID.randomUUID();
        UUID correlation = UUID.randomUUID();
        assertInvalid(new NotificationEventV1(id, "OrderConfirmed", 2, aggregate, correlation, NOW, data));
        assertInvalid(new NotificationEventV1(id, " ", 1, aggregate, correlation, NOW, data));
        assertInvalid(new NotificationEventV1(id, "OrderConfirmed", 1, null, correlation, NOW, data));
        assertInvalid(new NotificationEventV1(id, "OrderConfirmed", 1, aggregate, null, NOW, data));
        assertInvalid(new NotificationEventV1(id, "OrderConfirmed", 1, aggregate, correlation, null, data));
        assertInvalid(new NotificationEventV1(id, "OrderConfirmed", 1, aggregate, correlation, NOW, null));
    }

    @Test
    void ignoresValidEventsThatDoNotTriggerEmail() throws Exception {
        NotificationEventV1 event = new NotificationEventV1(UUID.randomUUID(), "PaymentPending", 1,
                UUID.randomUUID(), UUID.randomUUID(), NOW, mapper.readTree("{}"));

        service.ingest(event);

        verify(repository, never()).existsById(any());
        verify(repository, never()).save(any());
        verify(renderer, never()).render(any());
    }

    private void assertInvalid(NotificationEventV1 event) {
        assertThatThrownBy(() -> service.ingest(event)).hasMessageContaining("Invalid");
    }

    private NotificationEventV1 event() throws Exception {
        return new NotificationEventV1(UUID.randomUUID(), "OrderConfirmed", 1, UUID.randomUUID(),
                UUID.randomUUID(), NOW, mapper.readTree("{\"recipientEmail\":\"u@example.com\"}"));
    }
}
