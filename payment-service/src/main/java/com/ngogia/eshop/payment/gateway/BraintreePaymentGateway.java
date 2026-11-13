package com.ngogia.eshop.payment.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "eshop.payment.provider", havingValue = "BRAINTREE", matchIfMissing = true)
public class BraintreePaymentGateway implements PaymentGateway {
    private final String checkoutBaseUrl;

    public BraintreePaymentGateway(@Value("${eshop.braintree.checkout-base-url}") String checkoutBaseUrl) {
        if (checkoutBaseUrl == null || checkoutBaseUrl.isBlank()) {
            throw new IllegalArgumentException("Braintree checkout base URL is required");
        }
        this.checkoutBaseUrl = checkoutBaseUrl.replaceAll("/+$", "");
    }

    @Override
    public PaymentSession createSession(UUID paymentId, UUID orderId, long amount, String currency, Instant now) {
        if (!"VND".equals(currency)) throw new IllegalArgumentException("Braintree checkout currently supports VND");
        String reference = "bt_" + paymentId.toString().replace("-", "");
        return new PaymentSession("BRAINTREE", reference, checkoutBaseUrl + "/" + reference);
    }
}
