package com.ngogia.eshop.payment.gateway;

import com.braintreegateway.BraintreeGateway;
import com.braintreegateway.ClientTokenGateway;
import com.braintreegateway.Result;
import com.braintreegateway.Transaction;
import com.braintreegateway.TransactionGateway;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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

        var client = new BraintreeSdkClient(gateway, "vnd-account");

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
        var client = new BraintreeSdkClient(gateway, "");

        assertThat(client.sale("nonce", BigDecimal.ONE, "order", "bt-ref"))
                .isEqualTo(new BraintreeSaleResult(false, null, "declined"));

        when(transactions.sale(any())).thenThrow(new IllegalStateException("offline"));
        assertThatThrownBy(() -> client.sale("nonce", BigDecimal.ONE, "order", "bt-ref"))
                .isInstanceOf(PaymentProviderException.class).hasMessageContaining("failed");
        when(gateway.clientToken()).thenThrow(new IllegalStateException("offline"));
        assertThatThrownBy(client::generateClientToken)
                .isInstanceOf(PaymentProviderException.class).hasMessageContaining("token");
    }
}
