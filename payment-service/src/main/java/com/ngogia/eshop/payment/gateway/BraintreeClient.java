package com.ngogia.eshop.payment.gateway;

import java.math.BigDecimal;

public interface BraintreeClient {
    String generateClientToken();

    BraintreeSaleResult sale(String paymentMethodNonce, BigDecimal amount, String orderId, String idempotencyKey);

    BraintreeRefundResult refund(String transactionId, BigDecimal amount, String idempotencyKey);

    BraintreeTransactionResult findSale(String orderId, BigDecimal amount);
}
