package com.ngogia.eshop.payment.config;

import com.ngogia.eshop.payment.gateway.BraintreeSdkClient;
import com.ngogia.eshop.payment.gateway.PaymentProviderException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BraintreeConfigurationTest {
    private final BraintreeConfiguration configuration = new BraintreeConfiguration();

    @Test
    void keepsServiceBootableWhenSandboxCredentialsAreMissing() {
        var client = configuration.braintreeClient("SANDBOX", "", "", "", "");

        assertThatThrownBy(client::generateClientToken)
                .isInstanceOf(PaymentProviderException.class)
                .hasMessageContaining("Braintree sandbox is not configured");
    }

    @Test
    void createsSdkClientForConfiguredSandbox() {
        var client = configuration.braintreeClient("SANDBOX", "merchant", "public", "private", "vnd");

        assertThat(client).isInstanceOf(BraintreeSdkClient.class);
    }

    @Test
    void rejectsNonSandboxEnvironments() {
        assertThatIllegalArgumentException().isThrownBy(() ->
                configuration.braintreeClient("PRODUCTION", "merchant", "public", "private", ""));
    }
}
