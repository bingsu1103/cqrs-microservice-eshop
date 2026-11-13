package com.ngogia.eshop.payment.gateway;

import com.braintreegateway.BraintreeGateway;
import com.braintreegateway.Result;
import com.braintreegateway.Transaction;
import com.braintreegateway.TransactionRequest;
import org.springframework.beans.factory.annotation.Value;

import java.math.BigDecimal;

public class BraintreeSdkClient implements BraintreeClient {
    private final BraintreeGateway gateway;
    private final String merchantAccountId;

    public BraintreeSdkClient(BraintreeGateway gateway,
                              @Value("${eshop.braintree.merchant-account-id:}") String merchantAccountId) {
        this.gateway = gateway;
        this.merchantAccountId = merchantAccountId == null ? "" : merchantAccountId.trim();
    }

    @Override
    public String generateClientToken() {
        try {
            return gateway.clientToken().generate();
        } catch (RuntimeException exception) {
            throw new PaymentProviderException("Braintree client token could not be generated", exception);
        }
    }

    @Override
    public BraintreeSaleResult sale(String paymentMethodNonce, BigDecimal amount, String orderId,
                                    String idempotencyKey) {
        TransactionRequest request = new TransactionRequest()
                .amount(amount)
                .paymentMethodNonce(paymentMethodNonce)
                .orderId(orderId)
                .apiRequestKey(idempotencyKey);
        if (!merchantAccountId.isBlank()) request.merchantAccountId(merchantAccountId);
        request.options().submitForSettlement(true).done();
        try {
            Result<Transaction> result = gateway.transaction().sale(request);
            if (result.isSuccess()) {
                return new BraintreeSaleResult(true, result.getTarget().getId(), result.getMessage());
            }
            return new BraintreeSaleResult(false, null, result.getMessage());
        } catch (RuntimeException exception) {
            throw new PaymentProviderException("Braintree transaction request failed", exception);
        }
    }
}
