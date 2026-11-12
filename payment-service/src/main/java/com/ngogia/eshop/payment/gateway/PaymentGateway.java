package com.ngogia.eshop.payment.gateway;

import java.time.Instant;
import java.util.UUID;

public interface PaymentGateway {
    PaymentSession createSession(UUID paymentId, UUID orderId, long amount, String currency, Instant now);
}
