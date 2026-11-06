package com.ngogia.eshop.order.query.model;

import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import com.ngogia.eshop.order.query.data.OrderView;
import com.ngogia.eshop.order.shared.model.OrderStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID orderId,
        String orderNumber,
        List<OrderLineSnapshot> lines,
        ShippingAddress shippingAddress,
        long subtotalAmount,
        long shippingFee,
        long discountAmount,
        long totalAmount,
        String currency,
        OrderStatus status,
        String paymentReference,
        String failureReason,
        String cancellationReason,
        long version,
        Instant createdAt,
        Instant updatedAt
) {
    public static OrderResponse from(OrderView view) {
        return new OrderResponse(view.orderId(), view.orderNumber(), view.lines(), view.shippingAddress(),
                view.subtotalAmount(), view.shippingFee(), view.discountAmount(), view.totalAmount(),
                view.currency(), view.status(), view.paymentReference(), view.failureReason(),
                view.cancellationReason(), view.aggregateVersion(), view.createdAt(), view.updatedAt());
    }
}
