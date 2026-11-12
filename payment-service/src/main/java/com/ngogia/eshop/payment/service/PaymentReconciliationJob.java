package com.ngogia.eshop.payment.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "eshop.payment.reconciliation-enabled", havingValue = "true")
public class PaymentReconciliationJob {
    private final PaymentReconciliationService reconciliation;

    public PaymentReconciliationJob(PaymentReconciliationService reconciliation) {
        this.reconciliation = reconciliation;
    }

    @Scheduled(fixedDelayString = "${eshop.payment.reconciliation-fixed-delay:60000}")
    public void run() {
        reconciliation.reconcile();
    }
}
