package com.ngogia.eshop.order.query.data;

import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Document("order_views")
@CompoundIndex(name = "customer_created_idx", def = "{'customerId': 1, 'createdAt': -1}")
public record OrderView(
        @Id UUID orderId,
        String orderNumber,
        String customerId,
        List<OrderLineSnapshot> lines,
        ShippingAddress shippingAddress,
        long subtotalAmount,
        long shippingFee,
        long discountAmount,
        long totalAmount,
        String currency,
        OrderStatus status,
        String paymentUrl,
        String paymentReference,
        long refundedAmount,
        String lastRefundReference,
        String failureReason,
        String cancellationReason,
        long aggregateVersion,
        Instant createdAt,
        Instant updatedAt
) {
    public OrderView {
        lines = List.copyOf(lines);
    }
}
