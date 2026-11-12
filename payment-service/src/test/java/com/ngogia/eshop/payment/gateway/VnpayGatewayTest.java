package com.ngogia.eshop.payment.gateway;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VnpayGatewayTest {
    private static final String SECRET = "sandbox-secret";
    private final VnpayGateway gateway = new VnpayGateway("https://sandbox.vnpayment.vn/pay", "TESTCODE",
            SECRET, "http://localhost/return", "127.0.0.1", Duration.ofMinutes(15));

    @Test
    void createsSignedSandboxUrlUsingVnpayAmountAndVietnamTime() {
        UUID paymentId = UUID.fromString("10000000-0000-0000-0000-000000000001");
        var session = gateway.createSession(paymentId, UUID.randomUUID(), 50_000, "VND",
                Instant.parse("2026-11-10T07:00:00Z"));

        Map<String, String> params = query(session.paymentUrl());
        assertThat(session.providerTransactionReference()).isEqualTo("10000000000000000000000000000001");
        assertThat(params).containsEntry("vnp_Amount", "5000000")
                .containsEntry("vnp_CreateDate", "20261110140000")
                .containsEntry("vnp_ExpireDate", "20261110141500");
        assertThat(VnpaySigner.verify(params, SECRET)).isTrue();
    }

    @Test
    void rejectsUnsupportedCurrencyAndMissingConfiguration() {
        assertThatThrownBy(() -> gateway.createSession(UUID.randomUUID(), UUID.randomUUID(), 1, "USD",
                Instant.now())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("VND");
        assertThatThrownBy(() -> gateway.createSession(UUID.randomUUID(), UUID.randomUUID(), 1, "VND",
                Instant.now())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("5000");
        assertThatThrownBy(() -> new VnpayGateway("", "x", "y", "z", "127.0.0.1", Duration.ofMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("pay URL");
    }

    private Map<String, String> query(String url) {
        return Arrays.stream(URI.create(url).getRawQuery().split("&"))
                .map(part -> part.split("=", 2))
                .collect(Collectors.toMap(parts -> java.net.URLDecoder.decode(parts[0], java.nio.charset.StandardCharsets.UTF_8),
                        parts -> java.net.URLDecoder.decode(parts[1], java.nio.charset.StandardCharsets.UTF_8)));
    }
}
