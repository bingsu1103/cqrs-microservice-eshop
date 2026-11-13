package com.ngogia.eshop.order.notification;

import com.ngogia.eshop.order.command.event.OrderCancellationStartedEvent;
import com.ngogia.eshop.order.command.event.OrderCancelledEvent;
import com.ngogia.eshop.order.command.event.OrderConfirmedEvent;
import com.ngogia.eshop.order.command.event.OrderPlacedEvent;
import com.ngogia.eshop.order.command.event.PaymentSucceededEvent;
import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderNotificationEventHandlerTest {
    private static final UUID ORDER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final Instant NOW = Instant.parse("2026-11-13T09:00:00Z");
    private final OrderNotificationContextRepository contexts = mock(OrderNotificationContextRepository.class);
    private final OrderNotificationOutboxRepository outbox = mock(OrderNotificationOutboxRepository.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final OrderNotificationEventHandler handler = new OrderNotificationEventHandler(contexts, outbox, mapper);

    @Test
    void snapshotsCheckoutAndEnqueuesThreeEnrichedEvents() throws Exception {
        OrderPlacedEvent placed = placed();
        handler.on(placed);
        ArgumentCaptor<OrderNotificationContext> contextCaptor =
                ArgumentCaptor.forClass(OrderNotificationContext.class);
        verify(contexts).save(contextCaptor.capture());
        OrderNotificationContext context = contextCaptor.getValue();
        when(contexts.findById(ORDER_ID)).thenReturn(Optional.of(context));

        handler.on(new PaymentSucceededEvent(ORDER_ID, "pay-1", NOW.plusSeconds(1)));
        handler.on(new OrderConfirmedEvent(ORDER_ID, NOW.plusSeconds(2)));
        handler.on(new OrderCancellationStartedEvent(ORDER_ID, "customer request", NOW.plusSeconds(3)));
        handler.on(new OrderCancelledEvent(ORDER_ID, NOW.plusSeconds(4)));

        ArgumentCaptor<OrderNotificationOutbox> events = ArgumentCaptor.forClass(OrderNotificationOutbox.class);
        verify(outbox, org.mockito.Mockito.times(3)).save(events.capture());
        assertThat(events.getAllValues()).extracting(OrderNotificationOutbox::getEventType)
                .containsExactly("PaymentSucceeded", "OrderConfirmed", "OrderCancelled");
        Map<String, Object> paid = mapper.readValue(events.getAllValues().getFirst().getPayload(), Map.class);
        assertThat(paid).containsEntry("recipientEmail", "buyer@example.com")
                .containsEntry("orderNumber", "ORD-1").containsEntry("amount", 120000)
                .containsEntry("currency", "VND");
        assertThat(events.getAllValues().getLast().getPayload()).contains("customer request");
    }

    @Test
    void ignoresContextAndOutboxReplaysAndRejectsMissingContext() {
        when(contexts.existsById(ORDER_ID)).thenReturn(true);
        handler.on(placed());
        verify(contexts, never()).save(any());

        OrderNotificationContext context = new OrderNotificationContext(placed());
        when(contexts.findById(ORDER_ID)).thenReturn(Optional.of(context));
        when(outbox.existsByOrderIdAndEventType(ORDER_ID, "OrderConfirmed")).thenReturn(true);
        handler.on(new OrderConfirmedEvent(ORDER_ID, NOW));
        verify(outbox, never()).save(any());

        when(contexts.findById(ORDER_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> handler.on(new PaymentSucceededEvent(ORDER_ID, "pay", NOW)))
                .hasMessageContaining("Missing notification context");
    }

    @Test
    void cancellationWithoutStartUsesSafeFallback() {
        when(contexts.findById(ORDER_ID)).thenReturn(Optional.of(new OrderNotificationContext(placed())));
        handler.on(new OrderCancelledEvent(ORDER_ID, NOW));
        ArgumentCaptor<OrderNotificationOutbox> event = ArgumentCaptor.forClass(OrderNotificationOutbox.class);
        verify(outbox).save(event.capture());
        assertThat(event.getValue().getPayload()).contains("Order cancellation completed");
    }

    private OrderPlacedEvent placed() {
        var line = new OrderLineSnapshot(UUID.randomUUID(), UUID.randomUUID(), "Mouse", "M-1",
                Map.of(), 120000, "VND", 1);
        var address = new ShippingAddress("Buyer", "0900", "Street", "", "Ward", "District", "City", "VN");
        return new OrderPlacedEvent(ORDER_ID, "ORD-1", "customer-1", "buyer@example.com", "key-1",
                List.of(line), address, 120000, 0, 0, 120000, "VND", OrderStatus.PENDING, NOW);
    }
}
