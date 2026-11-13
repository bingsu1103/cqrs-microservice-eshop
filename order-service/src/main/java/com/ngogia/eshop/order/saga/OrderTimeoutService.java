package com.ngogia.eshop.order.saga;

import com.ngogia.eshop.order.command.command.StartOrderCancellationCommand;
import com.ngogia.eshop.order.query.data.OrderView;
import com.ngogia.eshop.order.query.data.OrderViewRepository;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;

@Service
public class OrderTimeoutService {
    private static final Logger log = LoggerFactory.getLogger(OrderTimeoutService.class);

    private final OrderViewRepository orders;
    private final CommandGateway commands;
    private final Clock clock;
    private final Duration stockReservationTimeout;
    private final Duration paymentStartTimeout;
    private final Duration paymentCompletionTimeout;

    public OrderTimeoutService(OrderViewRepository orders, CommandGateway commands, Clock clock,
                               @Value("${eshop.workflow.timeout.stock-reservation:PT5M}")
                               Duration stockReservationTimeout,
                               @Value("${eshop.workflow.timeout.payment-start:PT5M}")
                               Duration paymentStartTimeout,
                               @Value("${eshop.workflow.timeout.payment-completion:PT15M}")
                               Duration paymentCompletionTimeout) {
        this.orders = orders;
        this.commands = commands;
        this.clock = clock;
        this.stockReservationTimeout = positive(stockReservationTimeout, "stock reservation timeout");
        this.paymentStartTimeout = positive(paymentStartTimeout, "payment start timeout");
        this.paymentCompletionTimeout = positive(paymentCompletionTimeout, "payment completion timeout");
    }

    public void reconcile() {
        expire(OrderStatus.PENDING, stockReservationTimeout, "Stock reservation timed out");
        expire(OrderStatus.STOCK_RESERVED, paymentStartTimeout, "Payment creation timed out");
        expire(OrderStatus.PAYMENT_PENDING, paymentCompletionTimeout, "Payment completion timed out");
    }

    private void expire(OrderStatus status, Duration timeout, String reason) {
        var cutoff = clock.instant().minus(timeout);
        orders.findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(status, cutoff)
                .forEach(order -> cancel(order, reason));
    }

    private void cancel(OrderView order, String reason) {
        try {
            commands.sendAndWait(new StartOrderCancellationCommand(order.orderId(), reason, clock.instant()));
        } catch (RuntimeException exception) {
            log.warn("Could not cancel timed-out order {} in state {}: {}",
                    order.orderId(), order.status(), exception.getMessage());
        }
    }

    private static Duration positive(Duration duration, String name) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return duration;
    }
}
