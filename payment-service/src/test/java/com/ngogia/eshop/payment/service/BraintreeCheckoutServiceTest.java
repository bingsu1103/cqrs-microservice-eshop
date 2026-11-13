package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.event.PaymentIntegrationEventV1;
import com.ngogia.eshop.payment.event.PaymentOutboxService;
import com.ngogia.eshop.payment.gateway.BraintreeClient;
import com.ngogia.eshop.payment.gateway.BraintreeSaleResult;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BraintreeCheckoutServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-12T08:00:00Z");
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final BraintreeClient client = mock(BraintreeClient.class);
    private final PaymentOutboxService outbox = mock(PaymentOutboxService.class);
    private final BraintreeCheckoutService service = new BraintreeCheckoutService(payments, client, outbox,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void returnsTokenAndCompletesSaleWithOutboxEvent() {
        Payment payment = payment("BRAINTREE");
        when(payments.findByProviderTxnRef("bt_ref")).thenReturn(Optional.of(payment));
        when(payments.findOneByProviderTxnRef("bt_ref")).thenReturn(Optional.of(payment));
        when(client.generateClientToken()).thenReturn("token");
        when(client.sale("nonce", BigDecimal.valueOf(50_000), payment.getOrderId().toString(), "bt_ref"))
                .thenReturn(new BraintreeSaleResult(true, "sale-1", "ok"));

        assertThat(service.details("bt_ref"))
                .isEqualTo(new BraintreeCheckoutDetails("token", 50_000, "VND", "bt_ref"));
        assertThat(service.checkout("bt_ref", " nonce "))
                .isEqualTo(new BraintreeCheckoutResult("SUCCEEDED", "sale-1"));
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        ArgumentCaptor<PaymentIntegrationEventV1> event = ArgumentCaptor.forClass(PaymentIntegrationEventV1.class);
        verify(outbox).append(event.capture());
        assertThat(event.getValue().eventType()).isEqualTo("PaymentSucceeded");
        assertThat(event.getValue().data()).containsEntry("paymentReference", "sale-1");

        assertThat(service.checkout("bt_ref", "another-nonce").providerPaymentId()).isEqualTo("sale-1");
        verify(client, never()).sale("another-nonce", BigDecimal.valueOf(50_000),
                payment.getOrderId().toString(), "bt_ref");
    }

    @Test
    void leavesPaymentPendingWhenSandboxDeclines() {
        Payment payment = payment("BRAINTREE");
        when(payments.findByProviderTxnRef("bt_ref")).thenReturn(Optional.of(payment));
        when(client.sale("nonce", BigDecimal.valueOf(50_000), payment.getOrderId().toString(), "bt_ref"))
                .thenReturn(new BraintreeSaleResult(false, null, "processor declined"));

        assertThatThrownBy(() -> service.checkout("bt_ref", "nonce"))
                .isInstanceOf(BraintreeCheckoutConflict.class).hasMessageContaining("declined");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING);
        verify(outbox, never()).append(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsUnknownWrongProviderInvalidNonceAndCancelledPayment() {
        when(payments.findOneByProviderTxnRef("missing")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.details("missing")).isInstanceOf(PaymentNotFound.class);

        when(payments.findOneByProviderTxnRef("vnp")).thenReturn(Optional.of(payment("VNPAY")));
        assertThatThrownBy(() -> service.details("vnp")).isInstanceOf(PaymentNotFound.class);
        assertThatThrownBy(() -> service.checkout("bt_ref", " ")).isInstanceOf(IllegalArgumentException.class);

        Payment cancelled = payment("BRAINTREE");
        cancelled.cancel(NOW);
        when(payments.findOneByProviderTxnRef("cancelled")).thenReturn(Optional.of(cancelled));
        assertThatThrownBy(() -> service.details("cancelled")).isInstanceOf(BraintreeCheckoutConflict.class);
    }

    private Payment payment(String provider) {
        return new Payment(UUID.randomUUID(), UUID.randomUUID(), 50_000, "VND", UUID.randomUUID(), provider,
                provider.equals("BRAINTREE") ? "bt_ref" : "vnp", "http://checkout", NOW.minusSeconds(10));
    }
}
