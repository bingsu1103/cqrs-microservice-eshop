package com.ngogia.eshop.order.query.projection;

import com.ngogia.eshop.order.command.event.OrderCancellationStartedEvent;
import com.ngogia.eshop.order.command.event.OrderCancelledEvent;
import com.ngogia.eshop.order.command.event.OrderConfirmedEvent;
import com.ngogia.eshop.order.command.event.OrderPlacedEvent;
import com.ngogia.eshop.order.command.event.PaymentFailedEvent;
import com.ngogia.eshop.order.command.event.PaymentPendingEvent;
import com.ngogia.eshop.order.command.event.PaymentRefundedEvent;
import com.ngogia.eshop.order.command.event.PaymentRecoveryRequiredEvent;
import com.ngogia.eshop.order.command.event.PaymentSucceededEvent;
import com.ngogia.eshop.order.command.event.StockReservedEvent;
import com.ngogia.eshop.order.query.data.OrderView;
import com.ngogia.eshop.order.query.data.OrderViewRepository;
import com.ngogia.eshop.order.query.model.OrderPageResponse;
import com.ngogia.eshop.order.query.model.OrderResponse;
import com.ngogia.eshop.order.query.queries.GetOrderQuery;
import com.ngogia.eshop.order.query.queries.ListCustomerOrdersQuery;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ProcessingGroup("order-projection")
public class OrderProjection {
    private final OrderViewRepository repository;

    public OrderProjection(OrderViewRepository repository) {
        this.repository = repository;
    }

    @EventHandler
    public void on(OrderPlacedEvent event, @SequenceNumber long sequence) {
        if (repository.existsById(event.orderId())) return;
        repository.save(new OrderView(event.orderId(), event.orderNumber(), event.customerId(), event.lines(),
                event.shippingAddress(), event.subtotalAmount(), event.shippingFee(), event.discountAmount(),
                event.totalAmount(), event.currency(), event.status(), null, null, 0, null, null, null, sequence,
                event.occurredAt(), event.occurredAt()));
    }

    @EventHandler
    public void on(StockReservedEvent event, @SequenceNumber long sequence) {
        update(event.orderId(), sequence, OrderStatus.STOCK_RESERVED, event.occurredAt(), null, null, null, null);
    }

    @EventHandler
    public void on(PaymentPendingEvent event, @SequenceNumber long sequence) {
        update(event.orderId(), sequence, OrderStatus.PAYMENT_PENDING, event.occurredAt(), event.paymentUrl(), null,
                null, null);
    }

    @EventHandler
    public void on(PaymentSucceededEvent event, @SequenceNumber long sequence) {
        update(event.orderId(), sequence, OrderStatus.PAID, event.occurredAt(), null, event.paymentReference(), null,
                null);
    }

    @EventHandler
    public void on(PaymentFailedEvent event, @SequenceNumber long sequence) {
        update(event.orderId(), sequence, OrderStatus.PAYMENT_FAILED, event.occurredAt(), null, null, event.reason(),
                null);
    }

    @EventHandler
    public void on(PaymentRefundedEvent event, @SequenceNumber long sequence) {
        OrderView current = repository.findById(event.orderId())
                .orElseThrow(() -> new IllegalStateException("Order projection is missing: " + event.orderId()));
        if (current.aggregateVersion() >= sequence) return;
        repository.save(new OrderView(current.orderId(), current.orderNumber(), current.customerId(),
                current.lines(), current.shippingAddress(), current.subtotalAmount(), current.shippingFee(),
                current.discountAmount(), current.totalAmount(), current.currency(),
                event.fullyRefunded() ? OrderStatus.REFUNDED : current.status(), current.paymentUrl(),
                current.paymentReference(), event.cumulativeRefundedAmount(), event.providerRefundId(),
                current.failureReason(), current.cancellationReason(), sequence, current.createdAt(),
                event.occurredAt()));
    }

    @EventHandler
    public void on(PaymentRecoveryRequiredEvent event, @SequenceNumber long sequence) {
        update(event.orderId(), sequence, OrderStatus.PAYMENT_RECOVERY_REQUIRED, event.occurredAt(), null,
                event.paymentReference(), event.reason(), null);
    }

    @EventHandler
    public void on(OrderConfirmedEvent event, @SequenceNumber long sequence) {
        update(event.orderId(), sequence, OrderStatus.CONFIRMED, event.occurredAt(), null, null, null, null);
    }

    @EventHandler
    public void on(OrderCancellationStartedEvent event, @SequenceNumber long sequence) {
        update(event.orderId(), sequence, OrderStatus.CANCELLING, event.occurredAt(), null, null, null, event.reason());
    }

    @EventHandler
    public void on(OrderCancelledEvent event, @SequenceNumber long sequence) {
        update(event.orderId(), sequence, OrderStatus.CANCELLED, event.occurredAt(), null, null, null, null);
    }

    @QueryHandler
    public Optional<OrderResponse> handle(GetOrderQuery query) {
        return (query.admin() ? repository.findById(query.orderId())
                : repository.findByOrderIdAndCustomerId(query.orderId(), query.customerId()))
                .map(OrderResponse::from);
    }

    @QueryHandler
    public OrderPageResponse handle(ListCustomerOrdersQuery query) {
        var page = PageRequest.of(query.page(), query.size(), Sort.by(Sort.Direction.DESC, "createdAt"));
        var result = query.statuses() == null || query.statuses().isEmpty()
                ? repository.findAllByCustomerId(query.customerId(), page)
                : repository.findAllByCustomerIdAndStatusIn(query.customerId(), query.statuses(), page);
        return OrderPageResponse.from(result);
    }

    private void update(java.util.UUID orderId, long sequence, OrderStatus status, java.time.Instant updatedAt,
                        String paymentUrl, String paymentReference, String failureReason, String cancellationReason) {
        OrderView current = repository.findById(orderId)
                .orElseThrow(() -> new IllegalStateException("Order projection is missing: " + orderId));
        if (current.aggregateVersion() >= sequence) return;
        repository.save(new OrderView(current.orderId(), current.orderNumber(), current.customerId(),
                current.lines(), current.shippingAddress(), current.subtotalAmount(), current.shippingFee(),
                current.discountAmount(), current.totalAmount(), current.currency(), status,
                paymentUrl == null ? current.paymentUrl() : paymentUrl,
                paymentReference == null ? current.paymentReference() : paymentReference,
                current.refundedAmount(), current.lastRefundReference(),
                failureReason == null ? current.failureReason() : failureReason,
                cancellationReason == null ? current.cancellationReason() : cancellationReason,
                sequence, current.createdAt(), updatedAt));
    }
}
