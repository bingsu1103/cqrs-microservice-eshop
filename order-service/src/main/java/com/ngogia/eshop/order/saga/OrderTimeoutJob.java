package com.ngogia.eshop.order.saga;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "eshop.workflow.timeout.enabled", havingValue = "true")
public class OrderTimeoutJob {
    private final OrderTimeoutService timeouts;

    public OrderTimeoutJob(OrderTimeoutService timeouts) {
        this.timeouts = timeouts;
    }

    @Scheduled(fixedDelayString = "${eshop.workflow.timeout.fixed-delay:60000}")
    public void run() {
        timeouts.reconcile();
    }
}
