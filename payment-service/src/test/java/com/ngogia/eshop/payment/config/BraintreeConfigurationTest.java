package com.ngogia.eshop.payment.config;

import com.ngogia.eshop.payment.gateway.BraintreeSdkClient;
import com.ngogia.eshop.payment.gateway.PaymentProviderException;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BraintreeConfigurationTest {
    private final BraintreeConfiguration configuration = new BraintreeConfiguration();

    @Test
    void keepsServiceBootableWhenSandboxCredentialsAreMissing() {
        var client = configuration.braintreeClient("SANDBOX", "", "", "", "",
                Duration.ofSeconds(2), Duration.ofSeconds(8), CircuitBreakerRegistry.ofDefaults());

        assertThatThrownBy(client::generateClientToken)
                .isInstanceOf(PaymentProviderException.class)
                .hasMessageContaining("Braintree sandbox is not configured");
    }

    @Test
    void createsSdkClientForConfiguredSandbox() {
        var client = configuration.braintreeClient("SANDBOX", "merchant", "public", "private", "vnd",
                Duration.ofSeconds(2), Duration.ofSeconds(8), CircuitBreakerRegistry.ofDefaults());

        assertThat(client).isInstanceOf(BraintreeSdkClient.class);
    }

    @Test
    void rejectsNonSandboxEnvironments() {
        assertThatIllegalArgumentException().isThrownBy(() ->
                configuration.braintreeClient("PRODUCTION", "merchant", "public", "private", "",
                        Duration.ofSeconds(2), Duration.ofSeconds(8), CircuitBreakerRegistry.ofDefaults()));
    }

    @Test
    void configuresBraintreeConnectAndReadTimeouts() {
        var gateway = configuration.sandboxGateway("merchant", "public", "private",
                Duration.ofSeconds(2), Duration.ofSeconds(8));

        assertThat(gateway.getConfiguration().getConnectTimeout()).isEqualTo(2_000);
        assertThat(gateway.getConfiguration().getTimeout()).isEqualTo(8_000);
    }
}
