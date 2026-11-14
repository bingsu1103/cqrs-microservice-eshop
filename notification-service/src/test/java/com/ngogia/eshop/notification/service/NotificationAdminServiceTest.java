package com.ngogia.eshop.notification.service;

import com.ngogia.eshop.notification.domain.DeliveryStatus;
import com.ngogia.eshop.notification.domain.NotificationDelivery;
import com.ngogia.eshop.notification.domain.NotificationDeliveryTest;
import com.ngogia.eshop.notification.repository.NotificationDeliveryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NotificationAdminServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-14T03:00:00Z");
    private NotificationDeliveryRepository deliveries;
    private NotificationAdminService service;

    @BeforeEach
    void setUp() {
        deliveries = mock(NotificationDeliveryRepository.class);
        service = new NotificationAdminService(deliveries, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void listsRedactedDeliveryMetadataAndStats() {
        NotificationDelivery delivery = NotificationDeliveryTest.delivery();
        when(deliveries.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(delivery), PageRequest.of(0, 20), 1));
        when(deliveries.countByStatus(DeliveryStatus.PENDING)).thenReturn(2L);
        when(deliveries.countByStatus(DeliveryStatus.DEAD)).thenReturn(1L);
        when(deliveries.countByStatusAndSentAtAfter(DeliveryStatus.SENT, NOW.minusSeconds(86_400))).thenReturn(4L);

        var page = service.list(DeliveryStatus.PENDING, "example", 0, 20);

        assertThat(page.content()).singleElement().satisfies(item -> {
            assertThat(item.recipientEmail()).isEqualTo("u***@example.com");
            assertThat(item.subject()).isEqualTo("subject");
        });
        assertThat(service.stats()).isEqualTo(new NotificationStatsResponse(2, 4, 1));
        assertThatThrownBy(() -> service.list(null, null, -1, 20)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void readsAndRetriesDeadDelivery() {
        NotificationDelivery delivery = NotificationDeliveryTest.delivery();
        delivery.markFailed(NOW, "smtp down", 1, Duration.ofSeconds(1));
        when(deliveries.findById(delivery.getEventId())).thenReturn(Optional.of(delivery));
        when(deliveries.findByIdForUpdate(delivery.getEventId())).thenReturn(Optional.of(delivery));

        assertThat(service.get(delivery.getEventId()).status()).isEqualTo(DeliveryStatus.DEAD);
        assertThat(service.retry(delivery.getEventId()).status()).isEqualTo(DeliveryStatus.PENDING);

        UUID missing = UUID.randomUUID();
        when(deliveries.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(missing)).hasMessageContaining("404");
    }
}
