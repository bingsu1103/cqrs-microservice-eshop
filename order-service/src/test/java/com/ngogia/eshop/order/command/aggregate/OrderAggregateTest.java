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
import com.ngogia.eshop.order.command.model.ShippingAddress;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

class OrderAggregateTest {
    private static final UUID ORDER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID PRODUCT_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID SKU_ID = UUID.fromString("30000000-0000-0000-0000-000000000001");
    private static final Instant T0 = Instant.parse("2026-11-06T00:00:00Z");
    private static final Instant T1 = T0.plusSeconds(60);

    private AggregateTestFixture<OrderAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(OrderAggregate.class);
    }

    @Test
    void placesOrderWithServerCalculatedAmounts() {
        fixture.givenNoPriorActivity()
                .when(place())
                .expectSuccessfulHandlerExecution()
                .expectEvents(placed());
    }

    @Test
    void followsSuccessfulStateMachineAfterReplay() {
        fixture.given(placed())
                .when(new MarkStockReservedCommand(ORDER_ID, T1))
                .expectEvents(new StockReservedEvent(ORDER_ID, T1));

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new StockReservedEvent(ORDER_ID, T1))
                .when(new MarkPaymentPendingCommand(ORDER_ID, "https://pay", T1.plusSeconds(1)))
                .expectEvents(new PaymentPendingEvent(ORDER_ID, "https://pay", T1.plusSeconds(1)));

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new StockReservedEvent(ORDER_ID, T1),
                        new PaymentPendingEvent(ORDER_ID, "https://pay", T1.plusSeconds(1)))
                .when(new MarkPaymentSucceededCommand(ORDER_ID, "pay-1", T1.plusSeconds(2)))
                .expectEvents(new PaymentSucceededEvent(ORDER_ID, "pay-1", T1.plusSeconds(2)));

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new StockReservedEvent(ORDER_ID, T1),
                        new PaymentPendingEvent(ORDER_ID, "https://pay", T1.plusSeconds(1)),
                        new PaymentSucceededEvent(ORDER_ID, "pay-1", T1.plusSeconds(2)))
                .when(new ConfirmOrderCommand(ORDER_ID, T1.plusSeconds(3)))
                .expectEvents(new OrderConfirmedEvent(ORDER_ID, T1.plusSeconds(3)));
    }

    @Test
    void recordsPaymentFailureThenCompensates() {
        PaymentPendingEvent pending = new PaymentPendingEvent(ORDER_ID, "https://pay", T1);
        fixture.given(placed(), new StockReservedEvent(ORDER_ID, T1.minusSeconds(1)), pending)
                .when(new MarkPaymentFailedCommand(ORDER_ID, "declined", T1.plusSeconds(1)))
                .expectEvents(new PaymentFailedEvent(ORDER_ID, "declined", T1.plusSeconds(1)));

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new StockReservedEvent(ORDER_ID, T1.minusSeconds(1)), pending,
                        new PaymentFailedEvent(ORDER_ID, "declined", T1.plusSeconds(1)))
                .when(new StartOrderCancellationCommand(ORDER_ID, "payment failed", T1.plusSeconds(2)))
                .expectEvents(new OrderCancellationStartedEvent(
                        ORDER_ID, "payment failed", T1.plusSeconds(2)));

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new OrderCancellationStartedEvent(ORDER_ID, "stock rejected", T1))
                .when(new CompleteOrderCancellationCommand(ORDER_ID, T1.plusSeconds(1)))
                .expectEvents(new OrderCancelledEvent(ORDER_ID, T1.plusSeconds(1)));
    }

    @Test
    void rejectsOutOfOrderTransitionsAndPaidCancellation() {
        fixture.given(placed())
                .when(new MarkPaymentPendingCommand(ORDER_ID, "https://pay", T1))
                .expectException(IllegalStateException.class)
                .expectExceptionMessage("Payment can only start after stock is reserved");

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new StockReservedEvent(ORDER_ID, T1),
                        new PaymentPendingEvent(ORDER_ID, "https://pay", T1),
                        new PaymentSucceededEvent(ORDER_ID, "pay-1", T1))
                .when(new StartOrderCancellationCommand(ORDER_ID, "changed mind", T1.plusSeconds(1)))
                .expectExceptionMessage("Only an unpaid in-progress order can be cancelled");

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new OrderCancellationStartedEvent(ORDER_ID, "timeout", T1),
                        new OrderCancelledEvent(ORDER_ID, T1.plusSeconds(1)),
                        new PaymentRecoveryRequiredEvent(ORDER_ID, "late-pay", "late success", T1.plusSeconds(2)))
                .when(new StartOrderCancellationCommand(ORDER_ID, "force", T1.plusSeconds(3)))
                .expectExceptionMessage("Only an unpaid in-progress order can be cancelled");
    }

    @Test
    void makesRepeatedCancellationStartIdempotent() {
        fixture.given(placed(), new OrderCancellationStartedEvent(ORDER_ID, "user", T1))
                .when(new StartOrderCancellationCommand(ORDER_ID, "user retry", T1.plusSeconds(1)))
                .expectNoEvents();
    }

    @Test
    void makesRepeatedParticipantResultsIdempotent() {
        fixture.given(placed(), new StockReservedEvent(ORDER_ID, T1))
                .when(new MarkStockReservedCommand(ORDER_ID, T1.plusSeconds(1)))
                .expectNoEvents();

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new StockReservedEvent(ORDER_ID, T1),
                        new PaymentPendingEvent(ORDER_ID, "https://pay", T1.plusSeconds(1)),
                        new PaymentSucceededEvent(ORDER_ID, "pay-1", T1.plusSeconds(2)))
                .when(new MarkPaymentSucceededCommand(ORDER_ID, "pay-1", T1.plusSeconds(3)))
                .expectNoEvents();

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new StockReservedEvent(ORDER_ID, T1),
                        new PaymentPendingEvent(ORDER_ID, "https://pay", T1.plusSeconds(1)),
                        new PaymentSucceededEvent(ORDER_ID, "pay-1", T1.plusSeconds(2)))
                .when(new MarkPaymentSucceededCommand(ORDER_ID, "pay-2", T1.plusSeconds(3)))
                .expectExceptionMessage("Order already paid with another payment reference");
    }

    @Test
    void recordsPartialThenFullRefundIdempotently() {
        UUID partialId = UUID.randomUUID();
        UUID fullId = UUID.randomUUID();
        var paid = new PaymentSucceededEvent(ORDER_ID, "pay-1", T1);
        var partial = new PaymentRefundedEvent(ORDER_ID, partialId, 1_000_000, 1_000_000,
                false, "refund-1", T1.plusSeconds(1));
        fixture.given(placed(), paid)
                .when(new MarkPaymentRefundedCommand(ORDER_ID, partialId, 1_000_000, 1_000_000,
                        false, "refund-1", T1.plusSeconds(1)))
                .expectEvents(partial);

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), paid, partial)
                .when(new MarkPaymentRefundedCommand(ORDER_ID, fullId, 1_000_000, 2_000_000,
                        true, "refund-2", T1.plusSeconds(2)))
                .expectEvents(new PaymentRefundedEvent(ORDER_ID, fullId, 1_000_000, 2_000_000,
                        true, "refund-2", T1.plusSeconds(2)));

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), paid, partial)
                .when(new MarkPaymentRefundedCommand(ORDER_ID, partialId, 1_000_000, 1_000_000,
                        false, "refund-1", T1.plusSeconds(3)))
                .expectNoEvents();
    }

    @Test
    void rejectsInvalidRefundStateAndAmount() {
        fixture.given(placed())
                .when(new MarkPaymentRefundedCommand(ORDER_ID, UUID.randomUUID(), 1, 1,
                        false, "refund", T1))
                .expectExceptionMessage("Only a paid or confirmed order can record a refund");

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new PaymentSucceededEvent(ORDER_ID, "pay-1", T1))
                .when(new MarkPaymentRefundedCommand(ORDER_ID, UUID.randomUUID(), 1, 2_000_001,
                        true, "refund", T1))
                .expectExceptionMessage("Invalid cumulative refund amount");

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new PaymentSucceededEvent(ORDER_ID, "pay-1", T1))
                .when(new MarkPaymentRefundedCommand(ORDER_ID, UUID.randomUUID(), 0, 1,
                        false, "refund", T1.plusSeconds(1)))
                .expectExceptionMessage("Invalid cumulative refund amount");

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new PaymentSucceededEvent(ORDER_ID, "pay-1", T1))
                .when(new MarkPaymentRefundedCommand(ORDER_ID, UUID.randomUUID(), 2, 1,
                        false, "refund", T1.plusSeconds(1)))
                .expectExceptionMessage("Invalid cumulative refund amount");

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new PaymentSucceededEvent(ORDER_ID, "pay-1", T1))
                .when(new MarkPaymentRefundedCommand(ORDER_ID, UUID.randomUUID(), 1, 1,
                        true, "refund", T1.plusSeconds(1)))
                .expectExceptionMessage("Invalid cumulative refund amount");

        UUID partialId = UUID.randomUUID();
        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), new PaymentSucceededEvent(ORDER_ID, "pay-1", T1),
                        new PaymentRefundedEvent(ORDER_ID, partialId, 100, 100,
                                false, "refund-1", T1.plusSeconds(1)))
                .when(new MarkPaymentRefundedCommand(ORDER_ID, UUID.randomUUID(), 1, 100,
                        false, "refund-2", T1.plusSeconds(2)))
                .expectExceptionMessage("Invalid cumulative refund amount");
    }

    @Test
    void flagsLatePaymentAfterCancellationForRecovery() {
        var cancelled = new OrderCancelledEvent(ORDER_ID, T1);
        fixture.given(placed(), new OrderCancellationStartedEvent(ORDER_ID, "payment failed", T1), cancelled)
                .when(new MarkPaymentRecoveryRequiredCommand(ORDER_ID, "late-pay-1",
                        "VNPay success arrived after local cancellation", T1.plusSeconds(1)))
                .expectEvents(new PaymentRecoveryRequiredEvent(ORDER_ID, "late-pay-1",
                        "VNPay success arrived after local cancellation", T1.plusSeconds(1)));

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), cancelled, new PaymentRecoveryRequiredEvent(ORDER_ID, "late-pay-1",
                        "late", T1.plusSeconds(1)))
                .when(new MarkPaymentRecoveryRequiredCommand(ORDER_ID, "late-pay-1", "retry",
                        T1.plusSeconds(2)))
                .expectNoEvents();

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed(), cancelled, new PaymentRecoveryRequiredEvent(ORDER_ID, "late-pay-1",
                        "late", T1.plusSeconds(1)))
                .when(new MarkPaymentRecoveryRequiredCommand(ORDER_ID, "late-pay-2", "retry",
                        T1.plusSeconds(2)))
                .expectExceptionMessage("Order already has another late payment reference");

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.given(placed())
                .when(new MarkPaymentRecoveryRequiredCommand(ORDER_ID, "late-pay-1", "late",
                        T1.plusSeconds(1)))
                .expectExceptionMessage("Late payment recovery requires a cancelling or cancelled order");
    }

    @Test
    void rejectsEmptyDuplicateMixedCurrencyAndNegativeTotal() {
        fixture.givenNoPriorActivity()
                .when(new PlaceOrderCommand(ORDER_ID, "ORD-1", "customer", "key", List.of(),
                        address(), 0, 0, T0))
                .expectExceptionMessage("Order must contain at least one line");

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.givenNoPriorActivity()
                .when(new PlaceOrderCommand(ORDER_ID, "ORD-1", "customer", "key",
                        List.of(line(), line()), address(), 0, 0, T0))
                .expectExceptionMessage("Order SKU must be unique");

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        var usd = new OrderLineSnapshot(PRODUCT_ID, UUID.randomUUID(), "Mouse", "M-2", Map.of(),
                10, "USD", 1);
        fixture.givenNoPriorActivity()
                .when(new PlaceOrderCommand(ORDER_ID, "ORD-1", "customer", "key",
                        List.of(line(), usd), address(), 0, 0, T0))
                .expectExceptionMessage("Order lines must use one currency");

        fixture = new AggregateTestFixture<>(OrderAggregate.class);
        fixture.givenNoPriorActivity()
                .when(new PlaceOrderCommand(ORDER_ID, "ORD-1", "customer", "key",
                        List.of(line()), address(), 0, 3_000_000, T0))
                .expectExceptionMessage("Order total cannot be negative");
    }

    private PlaceOrderCommand place() {
        return new PlaceOrderCommand(ORDER_ID, " ORD-2026-000001 ", " customer-1 ", " checkout-1 ",
                List.of(line()), address(), 30_000, 20_000, T0);
    }

    private OrderPlacedEvent placed() {
        return new OrderPlacedEvent(ORDER_ID, "ORD-2026-000001", "customer-1", "checkout-1",
                List.of(line()), address(), 1_990_000, 30_000, 20_000, 2_000_000,
                "VND", OrderStatus.PENDING, T0);
    }

    private OrderLineSnapshot line() {
        return new OrderLineSnapshot(PRODUCT_ID, SKU_ID, "Keyboard X", "KB-X",
                Map.of("switch", "brown"), 995_000, "VND", 2);
    }

    private ShippingAddress address() {
        return new ShippingAddress("Nguyen Van A", "0900000000", "1 Nguyen Hue", "",
                "Ben Nghe", "District 1", "Ho Chi Minh City", "VN");
    }
}
