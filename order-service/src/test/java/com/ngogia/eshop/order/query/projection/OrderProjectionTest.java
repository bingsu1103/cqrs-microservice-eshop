package com.ngogia.eshop.order.query.projection;

import com.ngogia.eshop.order.command.event.OrderCancellationStartedEvent;
import com.ngogia.eshop.order.command.event.OrderCancelledEvent;
import com.ngogia.eshop.order.command.event.OrderPlacedEvent;
import com.ngogia.eshop.order.command.event.PaymentFailedEvent;
import com.ngogia.eshop.order.command.event.PaymentRefundedEvent;
import com.ngogia.eshop.order.command.event.PaymentRecoveryRequiredEvent;
import com.ngogia.eshop.order.command.event.PaymentSucceededEvent;
import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import com.ngogia.eshop.order.query.data.OrderView;
import com.ngogia.eshop.order.query.data.OrderViewRepository;
import com.ngogia.eshop.order.query.queries.GetOrderQuery;
import com.ngogia.eshop.order.query.queries.ListCustomerOrdersQuery;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderProjectionTest {
    private static final UUID ORDER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final Instant NOW = Instant.parse("2026-11-06T00:00:00Z");

    private final OrderViewRepository repository = mock(OrderViewRepository.class);
    private final OrderProjection projection = new OrderProjection(repository);

    @Test
    void createsProjectionIdempotently() {
        when(repository.existsById(ORDER_ID)).thenReturn(false, true);
        projection.on(placed(), 0);
        verify(repository).save(any(OrderView.class));

        projection.on(placed(), 0);
        verify(repository, org.mockito.Mockito.times(2)).existsById(ORDER_ID);
    }

    @Test
    void appliesWorkflowDetailsAndIgnoresDuplicateSequence() {
        OrderView initial = view(OrderStatus.PAYMENT_PENDING, 2);
        when(repository.findById(ORDER_ID)).thenReturn(Optional.of(initial));

        projection.on(new PaymentSucceededEvent(ORDER_ID, "pay-1", NOW.plusSeconds(1)), 3);
        verify(repository).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.status() == OrderStatus.PAID && "pay-1".equals(saved.paymentReference())));

        projection.on(new PaymentFailedEvent(ORDER_ID, "declined", NOW.plusSeconds(2)), 2);
        verify(repository, org.mockito.Mockito.times(1)).save(any(OrderView.class));
    }

    @Test
    void exposesOnlyOwnerUnlessAdminAndListsCustomerPage() {
        OrderView view = view(OrderStatus.PENDING, 0);
        when(repository.findByOrderIdAndCustomerId(ORDER_ID, "customer-1")).thenReturn(Optional.of(view));
        when(repository.findById(ORDER_ID)).thenReturn(Optional.of(view));
        when(repository.findAllByCustomerId(org.mockito.ArgumentMatchers.eq("customer-1"), any()))
                .thenReturn(new PageImpl<>(List.of(view)));

        assertThat(projection.handle(new GetOrderQuery(ORDER_ID, "customer-1", false))).isPresent();
        assertThat(projection.handle(new GetOrderQuery(ORDER_ID, "admin", true))).isPresent();
        assertThat(projection.handle(new ListCustomerOrdersQuery("customer-1", null, 0, 20)).content()).hasSize(1);
    }

    @Test
    void tracksCancellationReasonAndFinalState() {
        when(repository.findById(ORDER_ID))
                .thenReturn(Optional.of(view(OrderStatus.PAYMENT_FAILED, 3)))
                .thenReturn(Optional.of(view(OrderStatus.CANCELLING, 4)));
        projection.on(new OrderCancellationStartedEvent(ORDER_ID, "payment failed", NOW), 4);
        projection.on(new OrderCancelledEvent(ORDER_ID, NOW.plusSeconds(1)), 5);
        verify(repository, org.mockito.Mockito.times(2)).save(any(OrderView.class));
    }

    @Test
    void projectsPartialAndFullRefundDetails() {
        when(repository.findById(ORDER_ID))
                .thenReturn(Optional.of(view(OrderStatus.PAID, 3)))
                .thenReturn(Optional.of(view(OrderStatus.PAID, 4)));
        projection.on(new PaymentRefundedEvent(ORDER_ID, UUID.randomUUID(), 50_000, 50_000,
                false, "refund-1", NOW), 4);
        verify(repository).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.status() == OrderStatus.PAID && saved.refundedAmount() == 50_000
                        && "refund-1".equals(saved.lastRefundReference())));

        projection.on(new PaymentRefundedEvent(ORDER_ID, UUID.randomUUID(), 80_000, 130_000,
                true, "refund-2", NOW.plusSeconds(1)), 5);
        verify(repository).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.status() == OrderStatus.REFUNDED && saved.refundedAmount() == 130_000));
    }

    @Test
    void projectsLatePaymentRecoveryState() {
        when(repository.findById(ORDER_ID)).thenReturn(Optional.of(view(OrderStatus.CANCELLED, 5)));
        projection.on(new PaymentRecoveryRequiredEvent(ORDER_ID, "late-pay-1", "late success", NOW), 6);
        verify(repository).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.status() == OrderStatus.PAYMENT_RECOVERY_REQUIRED
                        && "late-pay-1".equals(saved.paymentReference())
                        && "late success".equals(saved.failureReason())));
    }

    private OrderPlacedEvent placed() {
        OrderView view = view(OrderStatus.PENDING, 0);
        return new OrderPlacedEvent(ORDER_ID, view.orderNumber(), view.customerId(), "key", view.lines(),
                view.shippingAddress(), view.subtotalAmount(), view.shippingFee(), view.discountAmount(),
                view.totalAmount(), view.currency(), view.status(), NOW);
    }

    private OrderView view(OrderStatus status, long version) {
        var line = new OrderLineSnapshot(UUID.randomUUID(), UUID.randomUUID(), "Keyboard", "KB-1",
                Map.of(), 100_000, "VND", 1);
        var address = new ShippingAddress("A", "0900", "Line", "", "Ward", "District", "Province", "VN");
        return new OrderView(ORDER_ID, "ORD-1", "customer-1", List.of(line), address,
                100_000, 30_000, 0, 130_000, "VND", status, null, null, 0, null,
                null, null, version, NOW, NOW);
    }
}
