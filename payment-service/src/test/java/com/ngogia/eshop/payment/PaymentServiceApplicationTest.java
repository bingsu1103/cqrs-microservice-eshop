package com.ngogia.eshop.payment;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentServiceApplicationTest {

    @Test
    void disablesTransparentJdkPostReplayBeforeProviderClientsStart() {
        System.setProperty("sun.net.http.retryPost", "true");

        PaymentServiceApplication.disableTransparentPostReplay();

        assertThat(System.getProperty("sun.net.http.retryPost")).isEqualTo("false");
    }
}
