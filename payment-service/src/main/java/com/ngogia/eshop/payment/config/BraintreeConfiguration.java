package com.ngogia.eshop.payment.config;

import com.braintreegateway.BraintreeGateway;
import com.braintreegateway.Environment;
import com.ngogia.eshop.payment.gateway.BraintreeClient;
import com.ngogia.eshop.payment.gateway.BraintreeSdkClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "eshop.payment.provider", havingValue = "BRAINTREE", matchIfMissing = true)
public class BraintreeConfiguration {
    @Bean
    BraintreeGateway braintreeGateway(@Value("${eshop.braintree.environment}") String environment,
                                      @Value("${eshop.braintree.merchant-id}") String merchantId,
                                      @Value("${eshop.braintree.public-key}") String publicKey,
                                      @Value("${eshop.braintree.private-key}") String privateKey) {
        if (!"SANDBOX".equalsIgnoreCase(environment)) {
            throw new IllegalArgumentException("Demo integration only permits Braintree SANDBOX");
        }
        return new BraintreeGateway(Environment.SANDBOX, required(merchantId, "merchant id"),
                required(publicKey, "public key"), required(privateKey, "private key"));
    }

    @Bean
    BraintreeClient braintreeClient(BraintreeGateway gateway,
                                    @Value("${eshop.braintree.merchant-account-id:}") String merchantAccountId) {
        return new BraintreeSdkClient(gateway, merchantAccountId);
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Braintree " + name + " is required");
        return value.trim();
    }
}
