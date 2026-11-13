package com.ngogia.eshop.payment.gateway;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BraintreePaymentGatewayTest {
    @Test
    void createsOpaqueSandboxCheckoutReference() {
        UUID paymentId = UUID.fromString("10000000-0000-0000-0000-000000000001");
        var gateway = new BraintreePaymentGateway("http://localhost:3000/payment/braintree/");

        var session = gateway.createSession(paymentId, UUID.randomUUID(), 50_000, "VND", Instant.EPOCH);

        assertThat(session.provider()).isEqualTo("BRAINTREE");
        assertThat(session.providerTransactionReference()).isEqualTo("bt_10000000000000000000000000000001");
        assertThat(session.paymentUrl()).endsWith("/bt_10000000000000000000000000000001");
    }

    @Test
    void rejectsMissingUrlAndUnsupportedCurrency() {
        assertThatThrownBy(() -> new BraintreePaymentGateway(" ")).hasMessageContaining("base URL");
        var gateway = new BraintreePaymentGateway("http://localhost");
        assertThatThrownBy(() -> gateway.createSession(UUID.randomUUID(), UUID.randomUUID(), 1, "USD", Instant.EPOCH))
                .hasMessageContaining("VND");
    }
}
