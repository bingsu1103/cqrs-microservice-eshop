package com.ngogia.eshop.payment.gateway;

import com.braintreegateway.BraintreeGateway;
import com.braintreegateway.ClientTokenGateway;
import com.braintreegateway.ResourceCollection;
import com.braintreegateway.Result;
import com.braintreegateway.Transaction;
import com.braintreegateway.TransactionGateway;
import com.braintreegateway.TransactionRefundRequest;
import com.braintreegateway.TransactionSearchRequest;
import com.braintreegateway.exceptions.NotFoundException;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BraintreeSdkClientTest {
    private final BraintreeGateway gateway = mock(BraintreeGateway.class);

    @Test
    void createsClientTokenAndSuccessfulSale() {
        ClientTokenGateway tokens = mock(ClientTokenGateway.class);
        TransactionGateway transactions = mock(TransactionGateway.class);
        @SuppressWarnings("unchecked") Result<Transaction> result = mock(Result.class);
        Transaction transaction = mock(Transaction.class);
        when(gateway.clientToken()).thenReturn(tokens);
        when(tokens.generate()).thenReturn("client-token");
        when(gateway.transaction()).thenReturn(transactions);
        when(transactions.sale(any())).thenReturn(result);
        when(result.isSuccess()).thenReturn(true);
        when(result.getTarget()).thenReturn(transaction);
        when(transaction.getId()).thenReturn("bt-sale-1");

        var client = client("vnd-account");

        assertThat(client.generateClientToken()).isEqualTo("client-token");
        assertThat(client.sale("nonce", BigDecimal.valueOf(50_000), "order-1", "bt-ref"))
                .isEqualTo(new BraintreeSaleResult(true, "bt-sale-1", null));
    }

    @Test
    void mapsDeclineAndProviderFailure() {
        TransactionGateway transactions = mock(TransactionGateway.class);
        @SuppressWarnings("unchecked") Result<Transaction> result = mock(Result.class);
        when(gateway.transaction()).thenReturn(transactions);
        when(transactions.sale(any())).thenReturn(result);
        when(result.isSuccess()).thenReturn(false);
        when(result.getMessage()).thenReturn("declined");
        var client = client("");

        assertThat(client.sale("nonce", BigDecimal.ONE, "order", "bt-ref"))
                .isEqualTo(new BraintreeSaleResult(false, null, "declined"));

        when(transactions.sale(any())).thenThrow(new IllegalStateException("offline"));
        assertThatThrownBy(() -> client.sale("nonce", BigDecimal.ONE, "order", "bt-ref"))
                .isInstanceOf(PaymentProviderException.class).hasMessageContaining("failed");
        when(gateway.clientToken()).thenThrow(new IllegalStateException("offline"));
        assertThatThrownBy(client::generateClientToken)
                .isInstanceOf(PaymentProviderException.class).hasMessageContaining("token");
    }

    @Test
    void mapsSuccessfulAndRejectedRefunds() {
        TransactionGateway transactions = mock(TransactionGateway.class);
        @SuppressWarnings("unchecked") Result<Transaction> success = mock(Result.class);
        @SuppressWarnings("unchecked") Result<Transaction> rejected = mock(Result.class);
        Transaction refund = mock(Transaction.class);
        when(gateway.transaction()).thenReturn(transactions);
        when(transactions.refund(org.mockito.ArgumentMatchers.eq("sale-1"),
                any(TransactionRefundRequest.class))).thenReturn(success, rejected);
        when(success.isSuccess()).thenReturn(true);
        when(success.getTarget()).thenReturn(refund);
        when(refund.getId()).thenReturn("refund-1");
        when(rejected.isSuccess()).thenReturn(false);
        when(rejected.getMessage()).thenReturn("not settled");
        var client = client("");

        assertThat(client.refund("sale-1", BigDecimal.TEN, "refund-key"))
                .isEqualTo(new BraintreeRefundResult(true, "refund-1", null));
        assertThat(client.refund("sale-1", BigDecimal.TEN, "refund-key"))
                .isEqualTo(new BraintreeRefundResult(false, null, "not settled"));
    }

    @Test
    void wrapsRefundProviderFailure() {
        TransactionGateway transactions = mock(TransactionGateway.class);
        when(gateway.transaction()).thenReturn(transactions);
        when(transactions.refund(org.mockito.ArgumentMatchers.eq("sale-1"),
                any(TransactionRefundRequest.class))).thenThrow(new IllegalStateException("offline"));

        assertThatThrownBy(() -> client("")
                .refund("sale-1", BigDecimal.TEN, "refund-key"))
                .isInstanceOf(PaymentProviderException.class).hasMessageContaining("refund");
    }

    @Test
    void findsAndMapsBraintreeSaleStatus() {
        TransactionGateway transactions = mock(TransactionGateway.class);
        @SuppressWarnings("unchecked") ResourceCollection<Transaction> matches = mock(ResourceCollection.class);
        Transaction transaction = mock(Transaction.class);
        when(gateway.transaction()).thenReturn(transactions);
        when(transactions.search(any(TransactionSearchRequest.class))).thenReturn(matches);
        when(matches.iterator()).thenAnswer(ignored -> java.util.List.of(transaction).iterator());
        when(transaction.getType()).thenReturn(Transaction.Type.SALE);
        when(transaction.getAmount()).thenReturn(BigDecimal.valueOf(50_000));
        when(transaction.getStatus()).thenReturn(Transaction.Status.SETTLING);
        when(transaction.getId()).thenReturn("sale-1");

        assertThat(client("").findSale("order-1", BigDecimal.valueOf(50_000)))
                .isEqualTo(new BraintreeTransactionResult(
                        BraintreeTransactionResult.State.SUCCEEDED, "sale-1", "SETTLING"));

        when(transaction.getStatus()).thenReturn(Transaction.Status.PROCESSOR_DECLINED);
        assertThat(client("").findSale("order-1", BigDecimal.valueOf(50_000)).state())
                .isEqualTo(BraintreeTransactionResult.State.FAILED);
    }

    @Test
    void keepsMissingAmbiguousAndProviderFailedLookupsNonTerminal() {
        TransactionGateway transactions = mock(TransactionGateway.class);
        @SuppressWarnings("unchecked") ResourceCollection<Transaction> matches = mock(ResourceCollection.class);
        Transaction first = matchingSale("sale-1");
        Transaction second = matchingSale("sale-2");
        when(gateway.transaction()).thenReturn(transactions);
        when(transactions.search(any(TransactionSearchRequest.class))).thenReturn(matches);
        when(matches.iterator()).thenReturn(java.util.List.<Transaction>of().iterator(),
                java.util.List.of(first, second).iterator());
        var client = client("");

        assertThat(client.findSale("order-1", BigDecimal.TEN).state())
                .isEqualTo(BraintreeTransactionResult.State.NOT_FOUND);
        assertThat(client.findSale("order-1", BigDecimal.TEN).state())
                .isEqualTo(BraintreeTransactionResult.State.PENDING);

        when(transactions.search(any(TransactionSearchRequest.class)))
                .thenThrow(new IllegalStateException("offline"));
        assertThatThrownBy(() -> client.findSale("order-1", BigDecimal.TEN))
                .isInstanceOf(PaymentProviderException.class).hasMessageContaining("lookup");
    }

    @Test
    void openCircuitStopsSaleWithoutRetryingProviderMutation() {
        TransactionGateway transactions = mock(TransactionGateway.class);
        when(gateway.transaction()).thenReturn(transactions);
        when(transactions.sale(any())).thenThrow(new IllegalStateException("offline"));
        CircuitBreakerRegistry registry = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50)
                .recordException(error -> error instanceof RuntimeException)
                .build());
        BraintreeSdkClient client = new BraintreeSdkClient(gateway, "", registry);

        assertThatThrownBy(() -> client.sale("nonce", BigDecimal.ONE, "order", "key-1"))
                .isInstanceOf(PaymentProviderException.class);
        assertThatThrownBy(() -> client.sale("nonce", BigDecimal.ONE, "order", "key-2"))
                .isInstanceOf(PaymentProviderException.class);
        assertThatThrownBy(() -> client.sale("nonce", BigDecimal.ONE, "order", "key-3"))
                .isInstanceOf(PaymentProviderException.class);

        verify(transactions, times(2)).sale(any());
    }

    @Test
    void missingTransactionDoesNotOpenSharedProviderCircuit() {
        TransactionGateway transactions = mock(TransactionGateway.class);
        when(gateway.transaction()).thenReturn(transactions);
        when(transactions.search(any(TransactionSearchRequest.class)))
                .thenThrow(new NotFoundException("missing"));
        CircuitBreakerRegistry registry = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50)
                .ignoreException(error -> error instanceof NotFoundException)
                .build());
        BraintreeSdkClient client = new BraintreeSdkClient(gateway, "", registry);

        for (int attempt = 0; attempt < 3; attempt++) {
            assertThatThrownBy(() -> client.findSale("missing", BigDecimal.ONE))
                    .isInstanceOf(PaymentProviderException.class);
        }

        assertThat(registry.circuitBreaker("braintreeProvider").getState())
                .isEqualTo(io.github.resilience4j.circuitbreaker.CircuitBreaker.State.CLOSED);
        assertThat(registry.circuitBreaker("braintreeProvider").getMetrics().getNumberOfBufferedCalls())
                .isZero();
        verify(transactions, times(3)).search(any(TransactionSearchRequest.class));
    }

    private BraintreeSdkClient client(String merchantAccountId) {
        return new BraintreeSdkClient(gateway, merchantAccountId, CircuitBreakerRegistry.ofDefaults());
    }

    private static Transaction matchingSale(String id) {
        Transaction transaction = mock(Transaction.class);
        when(transaction.getType()).thenReturn(Transaction.Type.SALE);
        when(transaction.getAmount()).thenReturn(BigDecimal.TEN);
        when(transaction.getId()).thenReturn(id);
        return transaction;
    }
}
