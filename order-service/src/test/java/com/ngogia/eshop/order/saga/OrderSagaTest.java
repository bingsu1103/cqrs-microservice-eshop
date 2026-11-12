package com.ngogia.eshop.order.saga;

import com.ngogia.eshop.order.command.event.OrderCancellationStartedEvent;
import com.ngogia.eshop.order.command.event.OrderCancelledEvent;
import com.ngogia.eshop.order.command.event.OrderConfirmedEvent;
import com.ngogia.eshop.order.command.event.OrderPlacedEvent;
import com.ngogia.eshop.order.command.event.PaymentPendingEvent;
import com.ngogia.eshop.order.command.event.PaymentSucceededEvent;
import com.ngogia.eshop.order.command.event.StockReservedEvent;
import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.axonframework.test.saga.SagaTestFixture;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class OrderSagaTest {
    private static final UUID ORDER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final Instant NOW = Instant.parse("2026-11-06T00:00:00Z");

    @Test
    void orchestratesHappyPathAndEndsAfterConfirmation() {
        OrderWorkflowDispatcher dispatcher = mock(OrderWorkflowDispatcher.class);
        SagaTestFixture<OrderSaga> fixture = new SagaTestFixture<>(OrderSaga.class);
        fixture.registerResource(dispatcher);
        OrderPlacedEvent placed = placed();

        fixture.givenNoPriorActivity()
                .whenAggregate(ORDER_ID.toString()).publishes(placed)
                .expectActiveSagas(1)
                .expectAssociationWith("orderId", ORDER_ID.toString());
        verify(dispatcher).reserveStock(ORDER_ID, placed.lines());

        fixture.whenAggregate(ORDER_ID.toString()).publishes(new StockReservedEvent(ORDER_ID, NOW.plusSeconds(1)))
                .expectActiveSagas(1);
        verify(dispatcher).createPayment(ORDER_ID, 130_000, "VND");

        fixture.whenAggregate(ORDER_ID.toString())
                .publishes(new PaymentPendingEvent(ORDER_ID, "https://pay", NOW.plusSeconds(2)))
                .expectActiveSagas(1);
        fixture.whenAggregate(ORDER_ID.toString())
                .publishes(new PaymentSucceededEvent(ORDER_ID, "pay-1", NOW.plusSeconds(3)))
                .expectActiveSagas(1);
        verify(dispatcher).confirmStock(ORDER_ID);

        fixture.whenAggregate(ORDER_ID.toString()).publishes(new OrderConfirmedEvent(ORDER_ID, NOW.plusSeconds(4)))
                .expectActiveSagas(0);
    }

    @Test
    void emitsCompensationAndEndsAfterCancellation() {
        OrderWorkflowDispatcher dispatcher = mock(OrderWorkflowDispatcher.class);
        SagaTestFixture<OrderSaga> fixture = new SagaTestFixture<>(OrderSaga.class);
        fixture.registerResource(dispatcher);
        fixture.givenAggregate(ORDER_ID.toString()).published(
                placed(), new StockReservedEvent(ORDER_ID, NOW.plusSeconds(1)),
                new PaymentPendingEvent(ORDER_ID, "https://pay", NOW.plusSeconds(2)));

        fixture.whenAggregate(ORDER_ID.toString()).publishes(
                        new OrderCancellationStartedEvent(ORDER_ID, "customer", NOW.plusSeconds(3)))
                .expectActiveSagas(1);
        verify(dispatcher).cancelPayment(ORDER_ID);
        verify(dispatcher).releaseStock(ORDER_ID);

        fixture.whenAggregate(ORDER_ID.toString()).publishes(new OrderCancelledEvent(ORDER_ID, NOW.plusSeconds(4)))
                .expectActiveSagas(0);
    }

    private OrderPlacedEvent placed() {
        var line = new OrderLineSnapshot(UUID.randomUUID(), UUID.randomUUID(), "Keyboard", "KB-1",
                Map.of(), 100_000, "VND", 1);
        var address = new ShippingAddress("A", "0900", "Line", "", "Ward", "District", "Province", "VN");
        return new OrderPlacedEvent(ORDER_ID, "ORD-1", "customer", "key", List.of(line), address,
                100_000, 30_000, 0, 130_000, "VND", OrderStatus.PENDING, NOW);
    }
}
