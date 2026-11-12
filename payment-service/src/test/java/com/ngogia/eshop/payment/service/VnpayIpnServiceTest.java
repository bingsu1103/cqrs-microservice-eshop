package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.event.PaymentIntegrationEventV1;
import com.ngogia.eshop.payment.event.PaymentOutboxService;
import com.ngogia.eshop.payment.gateway.VnpaySigner;
import com.ngogia.eshop.payment.integration.PaymentWebhookInbox;
import com.ngogia.eshop.payment.integration.PaymentWebhookInboxRepository;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VnpayIpnServiceTest {
    private static final String SECRET = "secret";
    private static final Instant NOW = Instant.parse("2026-11-10T07:00:00Z");
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PaymentWebhookInboxRepository inbox = mock(PaymentWebhookInboxRepository.class);
    private final PaymentOutboxService outbox = mock(PaymentOutboxService.class);
    private final VnpayIpnService service = new VnpayIpnService(payments, inbox, outbox,
            Clock.fixed(NOW, ZoneOffset.UTC), "TESTCODE", SECRET);

    @Test
    void confirmsSuccessfulSignedIpn() {
        Payment payment = payment();
        when(payments.findByProviderTxnRef("txn-ref")).thenReturn(Optional.of(payment));

        VnpayIpnResult result = service.process(signed("00", "00", "5000000"));

        assertThat(result.responseCode()).isEqualTo("00");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment.getProviderPaymentId()).isEqualTo("123456");
        verify(outbox).append(org.mockito.ArgumentMatchers.argThat(
                (PaymentIntegrationEventV1 event) -> event.eventType().equals("PaymentSucceeded")));
        verify(inbox).save(any(PaymentWebhookInbox.class));
    }

    @Test
    void recordsProviderFailure() {
        Payment payment = payment();
        when(payments.findByProviderTxnRef("txn-ref")).thenReturn(Optional.of(payment));

        VnpayIpnResult result = service.process(signed("24", "02", "5000000"));

        assertThat(result.responseCode()).isEqualTo("00");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(outbox).append(org.mockito.ArgumentMatchers.argThat(
                (PaymentIntegrationEventV1 event) -> event.eventType().equals("PaymentFailed")));
    }

    @Test
    void rejectsInvalidSignatureUnknownPaymentAndAmount() {
        Map<String, String> invalid = signed("00", "00", "5000000");
        invalid.put("vnp_SecureHash", "bad");
        assertThat(service.process(invalid).responseCode()).isEqualTo("97");

        assertThat(service.process(signed("00", "00", "5000000")).responseCode()).isEqualTo("01");

        when(payments.findByProviderTxnRef("txn-ref")).thenReturn(Optional.of(payment()));
        assertThat(service.process(signed("00", "00", "1")).responseCode()).isEqualTo("04");
        verify(outbox, never()).append(org.mockito.ArgumentMatchers.argThat(
                event -> event.eventType().equals("PaymentSucceeded")));
    }

    @Test
    void reportsAlreadyProcessedTerminalPayment() {
        Payment payment = payment();
        payment.fail("24", NOW);
        when(payments.findByProviderTxnRef("txn-ref")).thenReturn(Optional.of(payment));
        assertThat(service.process(signed("24", "02", "5000000")).responseCode()).isEqualTo("02");
    }

    @Test
    void rejectsEmptyAndDeduplicatesRecordedPayload() {
        assertThat(service.process(Map.of()).responseCode()).isEqualTo("99");

        Payment payment = payment();
        when(payments.findByProviderTxnRef("txn-ref")).thenReturn(Optional.of(payment));
        when(inbox.existsById(any())).thenReturn(true);
        assertThat(service.process(signed("00", "00", "5000000")).responseCode()).isEqualTo("02");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void flagsSuccessfulIpnThatArrivesAfterCancellation() {
        Payment payment = payment();
        payment.cancel(NOW.minusSeconds(1));
        when(payments.findByProviderTxnRef("txn-ref")).thenReturn(Optional.of(payment));

        VnpayIpnResult result = service.process(signed("00", "00", "5000000"));

        assertThat(result.responseCode()).isEqualTo("00");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        verify(outbox).append(org.mockito.ArgumentMatchers.argThat(
                (PaymentIntegrationEventV1 event) -> event.eventType().equals("PaymentLateSucceeded")));
        verify(inbox).save(any(PaymentWebhookInbox.class));
    }

    private Payment payment() {
        return new Payment(UUID.randomUUID(), UUID.randomUUID(), 50_000, "VND", UUID.randomUUID(),
                "txn-ref", "https://pay", NOW.minusSeconds(60));
    }

    private Map<String, String> signed(String response, String status, String amount) {
        Map<String, String> params = new HashMap<>();
        params.put("vnp_TmnCode", "TESTCODE");
        params.put("vnp_TxnRef", "txn-ref");
        params.put("vnp_Amount", amount);
        params.put("vnp_ResponseCode", response);
        params.put("vnp_TransactionStatus", status);
        params.put("vnp_TransactionNo", "123456");
        params.put("vnp_SecureHash", VnpaySigner.hmacSha512(SECRET, VnpaySigner.canonicalize(params)));
        return params;
    }
}
