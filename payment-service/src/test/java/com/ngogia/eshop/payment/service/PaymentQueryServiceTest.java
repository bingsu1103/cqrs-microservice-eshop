package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.domain.Refund;
import com.ngogia.eshop.payment.gateway.VnpayTransactionClient;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import com.ngogia.eshop.payment.repository.RefundRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PaymentQueryServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-14T03:00:00Z");
    private PaymentRepository payments;
    private RefundRepository refunds;
    private PaymentQueryService service;

    @BeforeEach
    void setUp() {
        payments = mock(PaymentRepository.class);
        refunds = mock(RefundRepository.class);
        service = new PaymentQueryService(payments, refunds, mock(VnpayTransactionClient.class),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void listsAndFiltersPaymentsWithBoundedPagination() {
        Payment payment = payment();
        when(payments.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(payment), PageRequest.of(0, 20), 1));

        var page = service.list(PaymentStatus.PENDING, "vnpay", payment.getOrderId().toString(), 0, 20);

        assertThat(page.content()).singleElement().satisfies(item -> {
            assertThat(item.paymentId()).isEqualTo(payment.getId());
            assertThat(item.provider()).isEqualTo("VNPAY");
        });
        assertThatThrownBy(() -> service.list(null, null, null, -1, 20))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void returnsDetailWithCommittedAndRefundableAmounts() {
        Payment payment = payment();
        payment.succeed("provider-1", NOW);
        Refund refund = new Refund(UUID.randomUUID(), payment.getId(), 20_000, "refund-key", "03",
                "partial", "admin", NOW);
        when(payments.findById(payment.getId())).thenReturn(Optional.of(payment));
        when(refunds.findByPaymentIdOrderByCreatedAtDesc(payment.getId())).thenReturn(List.of(refund));

        var detail = service.get(payment.getId());

        assertThat(detail.committedRefundAmount()).isEqualTo(20_000);
        assertThat(detail.refundableAmount()).isEqualTo(30_000);
        assertThat(detail.refunds()).singleElement().satisfies(item ->
                assertThat(item.reason()).isEqualTo("partial"));
    }

    @Test
    void returnsReconciliationQueueAndRejectsInvalidAge() {
        when(payments.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));
        assertThat(service.reconciliation(5, 0, 20).content()).isEmpty();
        assertThatThrownBy(() -> service.reconciliation(-1, 0, 20))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsUnknownPaymentDetail() {
        UUID missing = UUID.randomUUID();
        when(payments.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(missing)).isInstanceOf(PaymentNotFound.class);
    }

    private Payment payment() {
        return new Payment(UUID.randomUUID(), UUID.randomUUID(), 50_000, "VND", UUID.randomUUID(),
                "txn-1", "payment-url", NOW.minusSeconds(600));
    }
}
