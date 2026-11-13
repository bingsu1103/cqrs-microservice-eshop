package com.ngogia.eshop.order.saga;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.ngogia.eshop.order.command.event.OrderCancellationStartedEvent;
import com.ngogia.eshop.order.command.event.OrderCancelledEvent;
import com.ngogia.eshop.order.command.event.OrderConfirmedEvent;
import com.ngogia.eshop.order.command.event.OrderPlacedEvent;
import com.ngogia.eshop.order.command.event.PaymentFailedEvent;
import com.ngogia.eshop.order.command.event.PaymentPendingEvent;
import com.ngogia.eshop.order.command.event.PaymentSucceededEvent;
import com.ngogia.eshop.order.command.event.StockReservedEvent;
import org.axonframework.modelling.saga.EndSaga;
import org.axonframework.modelling.saga.SagaEventHandler;
import org.axonframework.modelling.saga.SagaLifecycle;
import org.axonframework.modelling.saga.StartSaga;
import org.axonframework.spring.stereotype.Saga;

import java.util.UUID;

@Saga
@JsonAutoDetect(fieldVisibility = Visibility.ANY)
public class OrderSaga {
    private UUID orderId;
    private long amount;
    private String currency;
    private boolean stockReserved;
    private boolean paymentPending;

    public OrderSaga() {}

    @StartSaga
    @SagaEventHandler(associationProperty = "orderId")
    public void on(OrderPlacedEvent event, OrderWorkflowDispatcher dispatcher) {
        orderId = event.orderId();
        amount = event.totalAmount();
        currency = event.currency();
        SagaLifecycle.associateWith("orderId", orderId.toString());
        dispatcher.reserveStock(orderId, event.lines());
    }

    @SagaEventHandler(associationProperty = "orderId")
    public void on(StockReservedEvent event, OrderWorkflowDispatcher dispatcher) {
        stockReserved = true;
        dispatcher.createPayment(orderId, amount, currency);
    }

    @SagaEventHandler(associationProperty = "orderId")
    public void on(PaymentPendingEvent ignored) {
        paymentPending = true;
    }

    @SagaEventHandler(associationProperty = "orderId")
    public void on(PaymentSucceededEvent event, OrderWorkflowDispatcher dispatcher) {
        paymentPending = false;
        dispatcher.confirmStock(orderId);
    }

    @SagaEventHandler(associationProperty = "orderId")
    public void on(PaymentFailedEvent event, OrderWorkflowDispatcher dispatcher) {
        paymentPending = false;
        if (stockReserved) dispatcher.releaseStock(orderId);
    }

    @SagaEventHandler(associationProperty = "orderId")
    public void on(OrderCancellationStartedEvent event, OrderWorkflowDispatcher dispatcher) {
        if (paymentPending) dispatcher.cancelPayment(orderId);
        if (stockReserved) dispatcher.releaseStock(orderId);
    }

    @EndSaga
    @SagaEventHandler(associationProperty = "orderId")
    public void on(OrderConfirmedEvent ignored) {}

    @EndSaga
    @SagaEventHandler(associationProperty = "orderId")
    public void on(OrderCancelledEvent ignored) {}
}
