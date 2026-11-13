package com.ngogia.eshop.order.notification;

import com.ngogia.eshop.order.command.event.OrderCancellationStartedEvent;
import com.ngogia.eshop.order.command.event.OrderCancelledEvent;
import com.ngogia.eshop.order.command.event.OrderConfirmedEvent;
import com.ngogia.eshop.order.command.event.OrderPlacedEvent;
import com.ngogia.eshop.order.command.event.PaymentSucceededEvent;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.config.ProcessingGroup;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

@Component
@ProcessingGroup("order-notification-outbox")
public class OrderNotificationEventHandler {
    private final OrderNotificationContextRepository contexts;
    private final OrderNotificationOutboxRepository outbox;
    private final ObjectMapper mapper;

    public OrderNotificationEventHandler(OrderNotificationContextRepository contexts,
                                         OrderNotificationOutboxRepository outbox, ObjectMapper mapper) {
        this.contexts = contexts;
        this.outbox = outbox;
        this.mapper = mapper;
    }

    @EventHandler
    public void on(OrderPlacedEvent event) {
        if (!contexts.existsById(event.orderId())) contexts.save(new OrderNotificationContext(event));
    }

    @EventHandler
    public void on(PaymentSucceededEvent event) {
        OrderNotificationContext context = context(event.orderId());
        enqueue(context, "PaymentSucceeded", event.occurredAt(), Map.of(
                "orderId", event.orderId(), "recipientEmail", context.getRecipientEmail(),
                "orderNumber", context.getOrderNumber(), "amount", context.getTotalAmount(),
                "currency", context.getCurrency(), "paymentReference", event.paymentReference()));
    }

    @EventHandler
    public void on(OrderConfirmedEvent event) {
        OrderNotificationContext context = context(event.orderId());
        enqueue(context, "OrderConfirmed", event.occurredAt(), Map.of(
                "orderId", event.orderId(), "recipientEmail", context.getRecipientEmail(),
                "orderNumber", context.getOrderNumber()));
    }

    @EventHandler
    public void on(OrderCancellationStartedEvent event) {
        context(event.orderId()).recordCancellationReason(event.reason());
    }

    @EventHandler
    public void on(OrderCancelledEvent event) {
        OrderNotificationContext context = context(event.orderId());
        String reason = context.getCancellationReason() == null
                ? "Order cancellation completed" : context.getCancellationReason();
        enqueue(context, "OrderCancelled", event.occurredAt(), Map.of(
                "orderId", event.orderId(), "recipientEmail", context.getRecipientEmail(),
                "orderNumber", context.getOrderNumber(), "reason", reason));
    }

    private OrderNotificationContext context(UUID orderId) {
        return contexts.findById(orderId)
                .orElseThrow(() -> new IllegalStateException("Missing notification context for order " + orderId));
    }

    private void enqueue(OrderNotificationContext context, String type, java.time.Instant occurredAt,
                         Map<String, Object> data) {
        if (outbox.existsByOrderIdAndEventType(context.getOrderId(), type)) return;
        try {
            outbox.save(new OrderNotificationOutbox(context.getOrderId(), type,
                    mapper.writeValueAsString(data), occurredAt));
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot serialize notification event " + type, exception);
        }
    }
}
