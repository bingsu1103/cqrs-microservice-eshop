package com.ngogia.eshop.order.command.aggregate;

import com.ngogia.eshop.order.command.command.CompleteOrderCancellationCommand;
import com.ngogia.eshop.order.command.command.ConfirmOrderCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentFailedCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentPendingCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentRefundedCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentRecoveryRequiredCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentSucceededCommand;
import com.ngogia.eshop.order.command.command.MarkStockReservedCommand;
import com.ngogia.eshop.order.command.command.PlaceOrderCommand;
import com.ngogia.eshop.order.command.command.StartOrderCancellationCommand;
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
import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Aggregate
public class OrderAggregate {

    @AggregateIdentifier
    private UUID orderId;
    private String customerId;
    private OrderStatus status;
    private long totalAmount;
    private String currency;
    private String paymentReference;
    private String paymentUrl;
    private long refundedAmount;
    private HashSet<UUID> refundIds;

    protected OrderAggregate() {
        // Required by Axon during event replay.
    }

    @CommandHandler
    public OrderAggregate(PlaceOrderCommand command) {
        validateCreate(command);
        long subtotal = command.lines().stream()
                .mapToLong(OrderLineSnapshot::lineTotal)
                .reduce(0, Math::addExact);
        long total = Math.subtractExact(Math.addExact(subtotal, command.shippingFee()), command.discountAmount());
        if (total < 0) throw new IllegalArgumentException("Order total cannot be negative");
        String currency = command.lines().getFirst().currency();
        if (command.lines().stream().anyMatch(line -> !currency.equals(line.currency()))) {
            throw new IllegalArgumentException("Order lines must use one currency");
        }
        AggregateLifecycle.apply(new OrderPlacedEvent(
                command.orderId(), command.orderNumber().strip(), command.customerId().strip(),
                command.recipientEmail().strip().toLowerCase(), command.idempotencyKey().strip(),
                command.lines(), command.shippingAddress(), subtotal,
                command.shippingFee(), command.discountAmount(), total, currency, OrderStatus.PENDING,
                command.occurredAt()));
    }

    @CommandHandler
    public void handle(MarkStockReservedCommand command) {
        if (status == OrderStatus.STOCK_RESERVED) return;
        requireState(OrderStatus.PENDING, "Stock can only be reserved for a pending order");
        AggregateLifecycle.apply(new StockReservedEvent(orderId, requiredTime(command.occurredAt())));
    }

    @CommandHandler
    public void handle(MarkPaymentPendingCommand command) {
        if (status == OrderStatus.PAYMENT_PENDING) {
            if (Objects.equals(paymentUrl, command.paymentUrl())) return;
            throw new IllegalStateException("Order already has another payment URL");
        }
        requireState(OrderStatus.STOCK_RESERVED, "Payment can only start after stock is reserved");
        AggregateLifecycle.apply(new PaymentPendingEvent(orderId, requiredText(command.paymentUrl(), "Payment URL"),
                requiredTime(command.occurredAt())));
    }

    @CommandHandler
    public void handle(MarkPaymentSucceededCommand command) {
        if (status == OrderStatus.PAID) {
            if (Objects.equals(paymentReference, command.paymentReference())) return;
            throw new IllegalStateException("Order already paid with another payment reference");
        }
        requireState(OrderStatus.PAYMENT_PENDING, "Payment success requires a pending payment");
        String reference = requiredText(command.paymentReference(), "Payment reference");
        AggregateLifecycle.apply(new PaymentSucceededEvent(orderId, reference, requiredTime(command.occurredAt())));
    }

    @CommandHandler
    public void handle(MarkPaymentFailedCommand command) {
        if (status == OrderStatus.PAYMENT_FAILED) return;
        requireState(OrderStatus.PAYMENT_PENDING, "Payment failure requires a pending payment");
        AggregateLifecycle.apply(new PaymentFailedEvent(orderId, requiredText(command.reason(), "Failure reason"),
                requiredTime(command.occurredAt())));
    }

    @CommandHandler
    public void handle(MarkPaymentRefundedCommand command) {
        if (refundIds != null && refundIds.contains(command.refundId())) return;
        if (status != OrderStatus.PAID && status != OrderStatus.CONFIRMED) {
            throw new IllegalStateException("Only a paid or confirmed order can record a refund");
        }
        Objects.requireNonNull(command.refundId(), "Refund id is required");
        if (command.amount() <= 0 || command.cumulativeRefundedAmount() <= refundedAmount
                || command.cumulativeRefundedAmount() > totalAmount
                || command.amount() > command.cumulativeRefundedAmount()
                || command.fullyRefunded() != (command.cumulativeRefundedAmount() == totalAmount)) {
            throw new IllegalArgumentException("Invalid cumulative refund amount");
        }
        AggregateLifecycle.apply(new PaymentRefundedEvent(orderId, command.refundId(), command.amount(),
                command.cumulativeRefundedAmount(), command.fullyRefunded(),
                requiredText(command.providerRefundId(), "Provider refund id"),
                requiredTime(command.occurredAt())));
    }

    @CommandHandler
    public void handle(MarkPaymentRecoveryRequiredCommand command) {
        if (status == OrderStatus.PAYMENT_RECOVERY_REQUIRED) {
            if (Objects.equals(paymentReference, command.paymentReference())) return;
            throw new IllegalStateException("Order already has another late payment reference");
        }
        if (status != OrderStatus.PAYMENT_FAILED && status != OrderStatus.CANCELLING
                && status != OrderStatus.CANCELLED) {
            throw new IllegalStateException("Late payment recovery requires a cancelling or cancelled order");
        }
        AggregateLifecycle.apply(new PaymentRecoveryRequiredEvent(orderId,
                requiredText(command.paymentReference(), "Payment reference"),
                requiredText(command.reason(), "Recovery reason"), requiredTime(command.occurredAt())));
    }

    @CommandHandler
    public void handle(ConfirmOrderCommand command) {
        if (status == OrderStatus.CONFIRMED) return;
        requireState(OrderStatus.PAID, "Only a paid order can be confirmed");
        AggregateLifecycle.apply(new OrderConfirmedEvent(orderId, requiredTime(command.occurredAt())));
    }

    @CommandHandler
    public void handle(StartOrderCancellationCommand command) {
        if (status == OrderStatus.CANCELLING || status == OrderStatus.CANCELLED) return;
        if (status != OrderStatus.PENDING && status != OrderStatus.STOCK_RESERVED
                && status != OrderStatus.PAYMENT_PENDING && status != OrderStatus.PAYMENT_FAILED) {
            throw new IllegalStateException("Only an unpaid in-progress order can be cancelled");
        }
        AggregateLifecycle.apply(new OrderCancellationStartedEvent(
                orderId, requiredText(command.reason(), "Cancellation reason"), requiredTime(command.occurredAt())));
    }

    @CommandHandler
    public void handle(CompleteOrderCancellationCommand command) {
        if (status == OrderStatus.CANCELLED) return;
        requireState(OrderStatus.CANCELLING, "Cancellation must be started before completion");
        AggregateLifecycle.apply(new OrderCancelledEvent(orderId, requiredTime(command.occurredAt())));
    }

    @EventSourcingHandler
    public void on(OrderPlacedEvent event) {
        orderId = event.orderId();
        customerId = event.customerId();
        status = event.status();
        totalAmount = event.totalAmount();
        currency = event.currency();
        refundedAmount = 0;
        refundIds = new HashSet<>();
    }

    @EventSourcingHandler
    public void on(StockReservedEvent ignored) { status = OrderStatus.STOCK_RESERVED; }

    @EventSourcingHandler
    public void on(PaymentPendingEvent event) {
        status = OrderStatus.PAYMENT_PENDING;
        paymentUrl = event.paymentUrl();
    }

    @EventSourcingHandler
    public void on(PaymentSucceededEvent event) {
        status = OrderStatus.PAID;
        paymentReference = event.paymentReference();
    }

    @EventSourcingHandler
    public void on(PaymentFailedEvent ignored) { status = OrderStatus.PAYMENT_FAILED; }

    @EventSourcingHandler
    public void on(PaymentRefundedEvent event) {
        refundedAmount = event.cumulativeRefundedAmount();
        if (refundIds == null) refundIds = new HashSet<>();
        refundIds.add(event.refundId());
        if (event.fullyRefunded()) status = OrderStatus.REFUNDED;
    }

    @EventSourcingHandler
    public void on(PaymentRecoveryRequiredEvent event) {
        status = OrderStatus.PAYMENT_RECOVERY_REQUIRED;
        paymentReference = event.paymentReference();
    }

    @EventSourcingHandler
    public void on(OrderConfirmedEvent ignored) { status = OrderStatus.CONFIRMED; }

    @EventSourcingHandler
    public void on(OrderCancellationStartedEvent ignored) { status = OrderStatus.CANCELLING; }

    @EventSourcingHandler
    public void on(OrderCancelledEvent ignored) { status = OrderStatus.CANCELLED; }

    private static void validateCreate(PlaceOrderCommand command) {
        Objects.requireNonNull(command.orderId(), "Order id is required");
        requiredText(command.orderNumber(), "Order number");
        requiredText(command.customerId(), "Customer id");
        String email = requiredText(command.recipientEmail(), "Recipient email");
        if (email.length() > 320 || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalArgumentException("Recipient email is invalid");
        }
        requiredText(command.idempotencyKey(), "Idempotency key");
        Objects.requireNonNull(command.shippingAddress(), "Shipping address is required");
        requiredTime(command.occurredAt());
        if (command.lines().isEmpty()) throw new IllegalArgumentException("Order must contain at least one line");
        if (command.shippingFee() < 0 || command.discountAmount() < 0) {
            throw new IllegalArgumentException("Shipping fee and discount cannot be negative");
        }
        HashSet<UUID> skus = new HashSet<>();
        for (OrderLineSnapshot line : command.lines()) {
            Objects.requireNonNull(line, "Order line is required");
            if (!skus.add(line.skuId())) throw new IllegalArgumentException("Order SKU must be unique");
        }
    }

    private void requireState(OrderStatus expected, String message) {
        if (status != expected) throw new IllegalStateException(message);
    }

    private static String requiredText(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required");
        return value.strip();
    }

    private static Instant requiredTime(Instant value) {
        return Objects.requireNonNull(value, "Occurred time is required");
    }
}
