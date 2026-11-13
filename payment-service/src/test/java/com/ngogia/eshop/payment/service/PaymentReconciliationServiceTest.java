package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.domain.Refund;
import com.ngogia.eshop.payment.domain.RefundStatus;
import com.ngogia.eshop.payment.gateway.BraintreeClient;
import com.ngogia.eshop.payment.gateway.BraintreeRefundResult;
import com.ngogia.eshop.payment.gateway.BraintreeTransactionResult;
import com.ngogia.eshop.payment.gateway.PaymentProviderException;
import com.ngogia.eshop.payment.gateway.VnpayTransactionClient;
import com.ngogia.eshop.payment.gateway.VnpayTransactionResult;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import com.ngogia.eshop.payment.repository.RefundRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentReconciliationServiceTest {
    @Test
    void queriesStalePaymentsAndRefundsWithoutFailingWholeBatch() {
        Instant now = Instant.parse("2026-11-11T06:00:00Z");
        PaymentRepository payments = mock(PaymentRepository.class);
        RefundRepository refunds = mock(RefundRepository.class);
        VnpayTransactionClient client = mock(VnpayTransactionClient.class);
        PaymentReconciliationLifecycle paymentLifecycle = mock(PaymentReconciliationLifecycle.class);
        RefundLifecycle refundLifecycle = mock(RefundLifecycle.class);
        Payment payment = payment(now);
        Payment unavailable = payment(now);
        Refund refund = new Refund(UUID.randomUUID(), payment.getId(), 10_000, "key", "03",
                "reason", "admin", now.minusSeconds(600));
        when(payments.findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(eq(PaymentStatus.PENDING), any()))
                .thenReturn(List.of(payment, unavailable));
        when(refunds.findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(eq(RefundStatus.PENDING), any()))
                .thenReturn(List.of(refund));
        when(payments.findById(payment.getId())).thenReturn(Optional.of(payment));
        VnpayTransactionResult result = new VnpayTransactionResult(
                "response", "00", "ok", "00", "vnp-1", "01");
        when(client.query(eq(payment), any(), eq(now))).thenReturn(result);
        when(client.query(eq(unavailable), any(), eq(now))).thenThrow(new PaymentProviderException("down"));
        VnpayTransactionResult refundResult = new VnpayTransactionResult(
                "refund-response", "00", "ok", "05", "vnp-refund-1", "03");
        when(client.refund(payment, refund, now)).thenReturn(refundResult);

        new PaymentReconciliationService(payments, refunds, client, Optional.empty(),
                paymentLifecycle, refundLifecycle,
                Clock.fixed(now, ZoneOffset.UTC), Duration.ofMinutes(5)).reconcile();

        verify(paymentLifecycle).apply(payment.getId(), result);
        verify(refundLifecycle).apply(refund.getId(), refundResult);
    }

    @Test
    void reconcilesBraintreeSaleAndRefundWithStableProviderKey() {
        Instant now = Instant.parse("2026-11-11T06:00:00Z");
        PaymentRepository payments = mock(PaymentRepository.class);
        RefundRepository refunds = mock(RefundRepository.class);
        VnpayTransactionClient vnpay = mock(VnpayTransactionClient.class);
        BraintreeClient braintree = mock(BraintreeClient.class);
        PaymentReconciliationLifecycle paymentLifecycle = mock(PaymentReconciliationLifecycle.class);
        RefundLifecycle refundLifecycle = mock(RefundLifecycle.class);
        Payment pending = braintreePayment(now);
        Payment succeeded = braintreePayment(now);
        succeeded.succeed("sale-1", now.minusSeconds(590));
        Refund refund = new Refund(UUID.randomUUID(), succeeded.getId(), 10_000, "key", "03",
                "reason", "admin", now.minusSeconds(580));
        when(payments.findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(eq(PaymentStatus.PENDING), any()))
                .thenReturn(List.of(pending));
        when(refunds.findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(eq(RefundStatus.PENDING), any()))
                .thenReturn(List.of(refund));
        when(payments.findById(succeeded.getId())).thenReturn(Optional.of(succeeded));
        var saleResult = new BraintreeTransactionResult(
                BraintreeTransactionResult.State.SUCCEEDED, "sale-2", "SETTLED");
        var refundResult = new BraintreeRefundResult(true, "refund-1", null);
        when(braintree.findSale(pending.getOrderId().toString(), java.math.BigDecimal.valueOf(50_000)))
                .thenReturn(saleResult);
        when(braintree.refund("sale-1", java.math.BigDecimal.valueOf(10_000), refund.getProviderRequestId()))
                .thenReturn(refundResult);

        new PaymentReconciliationService(payments, refunds, vnpay, Optional.of(braintree),
                paymentLifecycle, refundLifecycle, Clock.fixed(now, ZoneOffset.UTC), Duration.ofMinutes(5))
                .reconcile();

        verify(paymentLifecycle).apply(pending.getId(), saleResult);
        verify(refundLifecycle).apply(refund.getId(), refundResult);
    }

    private Payment payment(Instant now) {
        return new Payment(UUID.randomUUID(), UUID.randomUUID(), 50_000, "VND", UUID.randomUUID(),
                "txn-" + UUID.randomUUID(), "url", now.minusSeconds(600));
    }

    private Payment braintreePayment(Instant now) {
        return new Payment(UUID.randomUUID(), UUID.randomUUID(), 50_000, "VND", UUID.randomUUID(),
                "BRAINTREE", "txn-" + UUID.randomUUID(), "hosted-fields", now.minusSeconds(600));
    }
}
