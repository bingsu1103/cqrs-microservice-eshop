package com.ngogia.eshop.order.command.command;

import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PlaceOrderCommand(
        UUID orderId,
        String orderNumber,
        String customerId,
        String recipientEmail,
        String idempotencyKey,
        List<OrderLineSnapshot> lines,
        ShippingAddress shippingAddress,
        long shippingFee,
        long discountAmount,
        Instant occurredAt
) {
    public PlaceOrderCommand {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }

    public PlaceOrderCommand(UUID orderId, String orderNumber, String customerId, String idempotencyKey,
                             List<OrderLineSnapshot> lines, ShippingAddress shippingAddress,
                             long shippingFee, long discountAmount, Instant occurredAt) {
        this(orderId, orderNumber, customerId, "unknown@eshop.invalid", idempotencyKey, lines,
                shippingAddress, shippingFee, discountAmount, occurredAt);
    }
}
