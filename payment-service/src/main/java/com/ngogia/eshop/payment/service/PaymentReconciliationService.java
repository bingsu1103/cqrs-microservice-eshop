package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.domain.RefundStatus;
import com.ngogia.eshop.payment.gateway.BraintreeClient;
import com.ngogia.eshop.payment.gateway.PaymentProviderException;
import com.ngogia.eshop.payment.gateway.VnpayTransactionClient;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import com.ngogia.eshop.payment.repository.RefundRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentReconciliationService {
    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final VnpayTransactionClient vnpay;
    private final Optional<BraintreeClient> braintree;
    private final PaymentReconciliationLifecycle paymentLifecycle;
    private final RefundLifecycle refundLifecycle;
    private final Clock clock;
    private final Duration minimumAge;

    public PaymentReconciliationService(PaymentRepository payments, RefundRepository refunds,
                                        VnpayTransactionClient vnpay, Optional<BraintreeClient> braintree,
                                        PaymentReconciliationLifecycle paymentLifecycle,
                                        RefundLifecycle refundLifecycle, Clock clock,
                                        @Value("${eshop.payment.reconciliation-minimum-age:PT5M}")
                                        Duration minimumAge) {
        this.payments = payments;
        this.refunds = refunds;
        this.vnpay = vnpay;
        this.braintree = braintree;
        this.paymentLifecycle = paymentLifecycle;
        this.refundLifecycle = refundLifecycle;
        this.clock = clock;
        this.minimumAge = minimumAge;
    }

    public void reconcile() {
        var cutoff = clock.instant().minus(minimumAge);
        payments.findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(PaymentStatus.PENDING, cutoff)
                .forEach(this::reconcilePayment);
        refunds.findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(RefundStatus.PENDING, cutoff)
                .forEach(this::reconcileRefund);
    }

    private void reconcilePayment(com.ngogia.eshop.payment.domain.Payment payment) {
        try {
            if ("VNPAY".equals(payment.getProvider())) {
                var result = vnpay.query(payment, requestId(), clock.instant());
                paymentLifecycle.apply(payment.getId(), result);
            } else if ("BRAINTREE".equals(payment.getProvider()) && braintree.isPresent()) {
                var result = braintree.get().findSale(payment.getOrderId().toString(),
                        BigDecimal.valueOf(payment.getAmount()));
                paymentLifecycle.apply(payment.getId(), result);
            }
        } catch (PaymentProviderException ignored) {
            // Unknown provider outcome stays pending for the next bounded retry.
        }
    }

    private void reconcileRefund(com.ngogia.eshop.payment.domain.Refund refund) {
        try {
            var payment = payments.findById(refund.getPaymentId())
                    .orElseThrow(() -> new PaymentNotFound(refund.getPaymentId()));
            if ("VNPAY".equals(payment.getProvider())) {
                var result = vnpay.refund(payment, refund, clock.instant());
                refundLifecycle.apply(refund.getId(), result);
            } else if ("BRAINTREE".equals(payment.getProvider()) && braintree.isPresent()) {
                var result = braintree.get().refund(payment.getProviderPaymentId(),
                        BigDecimal.valueOf(refund.getAmount()), refund.getProviderRequestId());
                refundLifecycle.apply(refund.getId(), result);
            }
        } catch (PaymentProviderException | PaymentNotFound ignored) {
            // Missing/unknown provider state is not converted into a terminal financial state.
        }
    }

    private static String requestId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
