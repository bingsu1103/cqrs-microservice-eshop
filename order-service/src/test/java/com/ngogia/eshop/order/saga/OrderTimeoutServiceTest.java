package com.ngogia.eshop.order.saga;

import com.ngogia.eshop.order.command.command.StartOrderCancellationCommand;
import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import com.ngogia.eshop.order.query.data.OrderView;
import com.ngogia.eshop.order.query.data.OrderViewRepository;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderTimeoutServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-13T06:00:00Z");

    @Test
    void cancelsEachStaleWorkflowStageWithSpecificReason() {
        OrderViewRepository orders = mock(OrderViewRepository.class);
        CommandGateway commands = mock(CommandGateway.class);
        OrderView pending = view(OrderStatus.PENDING);
        OrderView stockReserved = view(OrderStatus.STOCK_RESERVED);
        OrderView paymentPending = view(OrderStatus.PAYMENT_PENDING);
        when(orders.findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                OrderStatus.PENDING, NOW.minus(Duration.ofMinutes(5)))).thenReturn(List.of(pending));
        when(orders.findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                OrderStatus.STOCK_RESERVED, NOW.minus(Duration.ofMinutes(6)))).thenReturn(List.of(stockReserved));
        when(orders.findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                OrderStatus.PAYMENT_PENDING, NOW.minus(Duration.ofMinutes(15))))
                .thenReturn(List.of(paymentPending));

        new OrderTimeoutService(orders, commands, Clock.fixed(NOW, ZoneOffset.UTC),
                Duration.ofMinutes(5), Duration.ofMinutes(6), Duration.ofMinutes(15)).reconcile();

        verify(commands).sendAndWait(new StartOrderCancellationCommand(
                pending.orderId(), "Stock reservation timed out", NOW));
        verify(commands).sendAndWait(new StartOrderCancellationCommand(
                stockReserved.orderId(), "Payment creation timed out", NOW));
        verify(commands).sendAndWait(new StartOrderCancellationCommand(
                paymentPending.orderId(), "Payment completion timed out", NOW));
    }

    @Test
    void continuesBatchWhenOneCancellationRacesWithAStateChange() {
        OrderViewRepository orders = mock(OrderViewRepository.class);
        CommandGateway commands = mock(CommandGateway.class);
        OrderView first = view(OrderStatus.PENDING);
        OrderView second = view(OrderStatus.PENDING);
        when(orders.findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                OrderStatus.PENDING, NOW.minus(Duration.ofMinutes(5)))).thenReturn(List.of(first, second));
        when(commands.sendAndWait(new StartOrderCancellationCommand(
                first.orderId(), "Stock reservation timed out", NOW))).thenThrow(new IllegalStateException("paid"));

        new OrderTimeoutService(orders, commands, Clock.fixed(NOW, ZoneOffset.UTC),
                Duration.ofMinutes(5), Duration.ofMinutes(5), Duration.ofMinutes(15)).reconcile();

        verify(commands).sendAndWait(new StartOrderCancellationCommand(
                second.orderId(), "Stock reservation timed out", NOW));
    }

    @Test
    void rejectsNonPositiveTimeouts() {
        assertThatThrownBy(() -> new OrderTimeoutService(mock(OrderViewRepository.class),
                mock(CommandGateway.class), Clock.systemUTC(), Duration.ZERO,
                Duration.ofMinutes(5), Duration.ofMinutes(15)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("positive");
    }

    private static OrderView view(OrderStatus status) {
        var line = new OrderLineSnapshot(UUID.randomUUID(), UUID.randomUUID(), "Keyboard", "KB-1",
                Map.of(), 100_000, "VND", 1);
        var address = new ShippingAddress("A", "0900", "Line", "", "Ward", "District", "Province", "VN");
        return new OrderView(UUID.randomUUID(), "ORD-1", "customer-1", List.of(line), address,
                100_000, 30_000, 0, 130_000, "VND", status, null, null, 0, null,
                null, null, 0, NOW.minusSeconds(3600), NOW.minusSeconds(1800));
    }
}
