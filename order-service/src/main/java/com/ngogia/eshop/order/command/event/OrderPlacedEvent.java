package com.ngogia.eshop.order.command.event;

import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import com.ngogia.eshop.order.shared.model.OrderStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderPlacedEvent(
        UUID orderId,
        String orderNumber,
        String customerId,
        String recipientEmail,
        String idempotencyKey,
        List<OrderLineSnapshot> lines,
        ShippingAddress shippingAddress,
        long subtotalAmount,
        long shippingFee,
        long discountAmount,
        long totalAmount,
        String currency,
        OrderStatus status,
        Instant occurredAt
) {
    public OrderPlacedEvent {
        lines = List.copyOf(lines);
    }

    public OrderPlacedEvent(UUID orderId, String orderNumber, String customerId, String idempotencyKey,
                            List<OrderLineSnapshot> lines, ShippingAddress shippingAddress,
                            long subtotalAmount, long shippingFee, long discountAmount, long totalAmount,
                            String currency, OrderStatus status, Instant occurredAt) {
        this(orderId, orderNumber, customerId, "unknown@eshop.invalid", idempotencyKey, lines,
                shippingAddress, subtotalAmount, shippingFee, discountAmount, totalAmount, currency, status,
                occurredAt);
    }
}
