package com.ngogia.eshop.payment.gateway;

import com.braintreegateway.BraintreeGateway;
import com.braintreegateway.Result;
import com.braintreegateway.ResourceCollection;
import com.braintreegateway.Transaction;
import com.braintreegateway.TransactionRefundRequest;
import com.braintreegateway.TransactionRequest;
import com.braintreegateway.TransactionSearchRequest;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.beans.factory.annotation.Value;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Supplier;

public class BraintreeSdkClient implements BraintreeClient {
    private static final Set<Transaction.Status> SUCCEEDED_STATUSES = EnumSet.of(
            Transaction.Status.AUTHORIZED,
            Transaction.Status.SUBMITTED_FOR_SETTLEMENT,
            Transaction.Status.SETTLING,
            Transaction.Status.SETTLED,
            Transaction.Status.SETTLEMENT_PENDING,
            Transaction.Status.SETTLEMENT_CONFIRMED);
    private static final Set<Transaction.Status> FAILED_STATUSES = EnumSet.of(
            Transaction.Status.AUTHORIZATION_EXPIRED,
            Transaction.Status.FAILED,
            Transaction.Status.GATEWAY_REJECTED,
            Transaction.Status.PROCESSOR_DECLINED,
            Transaction.Status.SETTLEMENT_DECLINED,
            Transaction.Status.VOIDED);
    private final BraintreeGateway gateway;
    private final String merchantAccountId;
    private final CircuitBreaker circuitBreaker;

    public BraintreeSdkClient(BraintreeGateway gateway,
                              @Value("${eshop.braintree.merchant-account-id:}") String merchantAccountId,
                              CircuitBreakerRegistry circuitBreakers) {
        this.gateway = gateway;
        this.merchantAccountId = merchantAccountId == null ? "" : merchantAccountId.trim();
        this.circuitBreaker = circuitBreakers.circuitBreaker("braintreeProvider");
    }

    @Override
    public String generateClientToken() {
        return execute(() -> gateway.clientToken().generate(), "Braintree client token could not be generated");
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
        return execute(() -> {
            Result<Transaction> result = gateway.transaction().sale(request);
            if (result.isSuccess()) {
                return new BraintreeSaleResult(true, result.getTarget().getId(), result.getMessage());
            }
            return new BraintreeSaleResult(false, null, result.getMessage());
        }, "Braintree transaction request failed");
    }

    @Override
    public BraintreeRefundResult refund(String transactionId, BigDecimal amount, String idempotencyKey) {
        TransactionRefundRequest request = new TransactionRefundRequest()
                .amount(amount)
                .apiRequestKey(idempotencyKey);
        return execute(() -> {
            Result<Transaction> result = gateway.transaction().refund(transactionId, request);
            if (result.isSuccess()) {
                return new BraintreeRefundResult(true, result.getTarget().getId(), result.getMessage());
            }
            return new BraintreeRefundResult(false, null, result.getMessage());
        }, "Braintree refund request failed");
    }

    @Override
    public BraintreeTransactionResult findSale(String orderId, BigDecimal amount) {
        TransactionSearchRequest request = new TransactionSearchRequest();
        request.orderId().is(orderId);
        return execute(() -> {
            ResourceCollection<Transaction> matches = gateway.transaction().search(request);
            Transaction match = null;
            for (Transaction transaction : matches) {
                if (Transaction.Type.SALE.equals(transaction.getType())
                        && amount.compareTo(transaction.getAmount()) == 0) {
                    if (match != null) {
                        return new BraintreeTransactionResult(BraintreeTransactionResult.State.PENDING,
                                null, "Multiple matching Braintree sales");
                    }
                    match = transaction;
                }
            }
            if (match == null) {
                return new BraintreeTransactionResult(BraintreeTransactionResult.State.NOT_FOUND,
                        null, "No matching Braintree sale");
            }
            BraintreeTransactionResult.State state = mapStatus(match.getStatus());
            return new BraintreeTransactionResult(state, match.getId(), match.getStatus().name());
        }, "Braintree transaction lookup failed");
    }

    private <T> T execute(Supplier<T> operation, String failureMessage) {
        try {
            return circuitBreaker.executeSupplier(operation);
        } catch (PaymentProviderException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new PaymentProviderException(failureMessage, exception);
        }
    }

    private static BraintreeTransactionResult.State mapStatus(Transaction.Status status) {
        if (SUCCEEDED_STATUSES.contains(status)) return BraintreeTransactionResult.State.SUCCEEDED;
        if (FAILED_STATUSES.contains(status)) return BraintreeTransactionResult.State.FAILED;
        return BraintreeTransactionResult.State.PENDING;
    }
}
