package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.event.PaymentIntegrationEventV1;
import com.ngogia.eshop.payment.event.PaymentOutboxService;
import com.ngogia.eshop.payment.gateway.BraintreeClient;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;

@Service
@ConditionalOnProperty(name = "eshop.payment.provider", havingValue = "BRAINTREE", matchIfMissing = true)
public class BraintreeCheckoutService {
    private final PaymentRepository payments;
    private final BraintreeClient braintree;
    private final PaymentOutboxService outbox;
    private final Clock clock;

    public BraintreeCheckoutService(PaymentRepository payments, BraintreeClient braintree,
                                    PaymentOutboxService outbox, Clock clock) {
        this.payments = payments;
        this.braintree = braintree;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public BraintreeCheckoutDetails details(String providerReference) {
        Payment payment = readPayment(providerReference);
        requirePendingOrSucceeded(payment);
        return new BraintreeCheckoutDetails(braintree.generateClientToken(), payment.getAmount(),
                payment.getCurrency(), payment.getProviderTxnRef());
    }

    @Transactional
    public BraintreeCheckoutResult checkout(String providerReference, String paymentMethodNonce) {
        if (paymentMethodNonce == null || paymentMethodNonce.isBlank()) {
            throw new IllegalArgumentException("Braintree payment method nonce is required");
        }
        Payment payment = payment(providerReference);
        if (payment.getStatus() == PaymentStatus.SUCCEEDED) {
            return new BraintreeCheckoutResult(payment.getStatus().name(), payment.getProviderPaymentId());
        }
        requirePendingOrSucceeded(payment);

        var sale = braintree.sale(paymentMethodNonce.trim(), BigDecimal.valueOf(payment.getAmount()),
                payment.getOrderId().toString(), payment.getProviderTxnRef());
        if (!sale.successful()) {
            throw new BraintreeCheckoutConflict(safeMessage(sale.message()));
        }

        var now = clock.instant();
        payment.succeed(sale.transactionId(), now);
        outbox.append(new PaymentIntegrationEventV1(UUID.randomUUID(), "PaymentSucceeded", 1,
                payment.getId(), payment.getIdempotencyKey(), now,
                Map.of("orderId", payment.getOrderId(), "paymentReference", sale.transactionId())));
        return new BraintreeCheckoutResult(payment.getStatus().name(), sale.transactionId());
    }

    private Payment payment(String providerReference) {
        return payment(providerReference, true);
    }

    private Payment readPayment(String providerReference) {
        return payment(providerReference, false);
    }

    private Payment payment(String providerReference, boolean lock) {
        if (providerReference == null || providerReference.isBlank()) {
            throw new IllegalArgumentException("Payment reference is required");
        }
        var found = lock ? payments.findByProviderTxnRef(providerReference)
                : payments.findOneByProviderTxnRef(providerReference);
        Payment payment = found
                .orElseThrow(() -> new PaymentNotFound(providerReference));
        if (!"BRAINTREE".equals(payment.getProvider())) {
            throw new PaymentNotFound(providerReference);
        }
        return payment;
    }

    private static void requirePendingOrSucceeded(Payment payment) {
        if (payment.getStatus() != PaymentStatus.PENDING && payment.getStatus() != PaymentStatus.SUCCEEDED) {
            throw new BraintreeCheckoutConflict("Payment is no longer available for checkout");
        }
    }

    private static String safeMessage(String message) {
        return message == null || message.isBlank() ? "Braintree declined the sandbox transaction" : message;
    }
}
