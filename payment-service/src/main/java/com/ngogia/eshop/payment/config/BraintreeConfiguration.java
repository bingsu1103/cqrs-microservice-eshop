package com.ngogia.eshop.payment.config;

import com.braintreegateway.BraintreeGateway;
import com.braintreegateway.Environment;
import com.ngogia.eshop.payment.gateway.BraintreeClient;
import com.ngogia.eshop.payment.gateway.BraintreeSdkClient;
import com.ngogia.eshop.payment.gateway.BraintreeRefundResult;
import com.ngogia.eshop.payment.gateway.BraintreeSaleResult;
import com.ngogia.eshop.payment.gateway.BraintreeTransactionResult;
import com.ngogia.eshop.payment.gateway.PaymentProviderException;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
@ConditionalOnProperty(name = "eshop.payment.provider", havingValue = "BRAINTREE", matchIfMissing = true)
public class BraintreeConfiguration {
    private static final Logger LOGGER = LoggerFactory.getLogger(BraintreeConfiguration.class);

    @Bean
    BraintreeClient braintreeClient(@Value("${eshop.braintree.environment}") String environment,
                                    @Value("${eshop.braintree.merchant-id}") String merchantId,
                                    @Value("${eshop.braintree.public-key}") String publicKey,
                                    @Value("${eshop.braintree.private-key}") String privateKey,
                                    @Value("${eshop.braintree.merchant-account-id:}") String merchantAccountId,
                                    @Value("${eshop.braintree.connect-timeout:PT2S}") Duration connectTimeout,
                                    @Value("${eshop.braintree.read-timeout:PT10S}") Duration readTimeout,
                                    CircuitBreakerRegistry circuitBreakers) {
        if (!"SANDBOX".equalsIgnoreCase(environment)) {
            throw new IllegalArgumentException("Demo integration only permits Braintree SANDBOX");
        }
        if (isBlank(merchantId) || isBlank(publicKey) || isBlank(privateKey)) {
            LOGGER.warn("Braintree sandbox credentials are missing; payment provider calls will return 502");
            return new UnconfiguredBraintreeClient();
        }
        BraintreeGateway gateway = sandboxGateway(merchantId, publicKey, privateKey, connectTimeout, readTimeout);
        return new BraintreeSdkClient(gateway, merchantAccountId, circuitBreakers);
    }

    BraintreeGateway sandboxGateway(String merchantId, String publicKey, String privateKey,
                                     Duration connectTimeout, Duration readTimeout) {
        BraintreeGateway gateway = new BraintreeGateway(Environment.SANDBOX, merchantId.trim(),
                publicKey.trim(), privateKey.trim());
        gateway.getConfiguration().setConnectTimeout(Math.toIntExact(connectTimeout.toMillis()));
        gateway.getConfiguration().setTimeout(Math.toIntExact(readTimeout.toMillis()));
        return gateway;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static final class UnconfiguredBraintreeClient implements BraintreeClient {
        private static PaymentProviderException unavailable() {
            return new PaymentProviderException(
                    "Braintree sandbox is not configured. Set BRAINTREE_MERCHANT_ID, BRAINTREE_PUBLIC_KEY and BRAINTREE_PRIVATE_KEY");
        }

        @Override
        public String generateClientToken() {
            throw unavailable();
        }

        @Override
        public BraintreeSaleResult sale(String paymentMethodNonce, java.math.BigDecimal amount,
                                        String orderId, String idempotencyKey) {
            throw unavailable();
        }

        @Override
        public BraintreeRefundResult refund(String transactionId, java.math.BigDecimal amount,
                                            String idempotencyKey) {
            throw unavailable();
        }

        @Override
        public BraintreeTransactionResult findSale(String orderId, java.math.BigDecimal amount) {
            throw unavailable();
        }
    }
}
