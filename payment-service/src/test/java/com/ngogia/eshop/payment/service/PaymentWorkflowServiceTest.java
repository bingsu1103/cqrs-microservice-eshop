package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.event.PaymentIntegrationEventV1;
import com.ngogia.eshop.payment.event.PaymentOutboxService;
import com.ngogia.eshop.payment.gateway.PaymentGateway;
import com.ngogia.eshop.payment.gateway.PaymentSession;
import com.ngogia.eshop.payment.integration.PaymentCommandInbox;
import com.ngogia.eshop.payment.integration.PaymentCommandInboxRepository;
import com.ngogia.eshop.payment.integration.WorkflowCommandV1;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentWorkflowServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-10T07:00:00Z");
    private static final UUID ORDER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PaymentCommandInboxRepository inbox = mock(PaymentCommandInboxRepository.class);
    private final PaymentGateway gateway = mock(PaymentGateway.class);
    private final PaymentOutboxService outbox = mock(PaymentOutboxService.class);
    private final PaymentWorkflowService service = new PaymentWorkflowService(payments, inbox, gateway, outbox,
            Clock.fixed(NOW, ZoneOffset.UTC));
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void createsPendingVnpayPaymentAndRecordsCommand() throws Exception {
        UUID commandId = UUID.randomUUID();
        when(gateway.createSession(any(), org.mockito.ArgumentMatchers.eq(ORDER_ID),
                org.mockito.ArgumentMatchers.eq(50_000L), org.mockito.ArgumentMatchers.eq("VND"),
                org.mockito.ArgumentMatchers.eq(NOW)))
                .thenReturn(new PaymentSession("BRAINTREE", "txn-ref", "https://checkout/pay"));

        service.handle(command(commandId, "CREATE_PAYMENT", "{\"amount\":50000,\"currency\":\"VND\"}"));

        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(payments).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(saved.getValue().getProvider()).isEqualTo("BRAINTREE");
        ArgumentCaptor<PaymentIntegrationEventV1> event = ArgumentCaptor.forClass(PaymentIntegrationEventV1.class);
        verify(outbox).append(event.capture());
        assertThat(event.getValue().eventType()).isEqualTo("PaymentPending");
        assertThat(event.getValue().data()).containsEntry("paymentUrl", "https://checkout/pay");
        verify(inbox).save(any(PaymentCommandInbox.class));
    }

    @Test
    void ignoresDuplicateCommandAndRejectsConflictingExistingPayment() throws Exception {
        UUID commandId = UUID.randomUUID();
        when(inbox.existsById(commandId)).thenReturn(true);
        service.handle(command(commandId, "CREATE_PAYMENT", "{\"amount\":50000,\"currency\":\"VND\"}"));
        verify(gateway, never()).createSession(any(), any(), org.mockito.ArgumentMatchers.anyLong(), any(), any());

        Payment existing = payment(40_000);
        when(inbox.existsById(commandId)).thenReturn(false);
        when(payments.findByOrderId(ORDER_ID)).thenReturn(Optional.of(existing));
        assertThatThrownBy(() -> service.handle(command(commandId, "CREATE_PAYMENT",
                "{\"amount\":50000,\"currency\":\"VND\"}")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("different terms");
    }

    @Test
    void cancelsPendingPaymentAndEmitsCompletion() throws Exception {
        Payment payment = payment(50_000);
        when(payments.findByOrderId(ORDER_ID)).thenReturn(Optional.of(payment));

        service.handle(command(UUID.randomUUID(), "CANCEL_PAYMENT", "{\"orderId\":\"" + ORDER_ID + "\"}"));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
        verify(outbox).append(org.mockito.ArgumentMatchers.argThat(
                event -> event.eventType().equals("PaymentCancellationCompleted")));
    }

    @Test
    void rejectsMalformedAndUnknownCommands() throws Exception {
        assertThatThrownBy(() -> service.handle(new WorkflowCommandV1(null, "CREATE_PAYMENT", 1,
                ORDER_ID, NOW, mapper.readTree("{}")))).hasMessageContaining("envelope");
        assertThatThrownBy(() -> service.handle(command(UUID.randomUUID(), "OTHER", "{}")))
                .hasMessageContaining("Unsupported");
        assertThatThrownBy(() -> service.handle(command(UUID.randomUUID(), "CREATE_PAYMENT",
                "{\"amount\":0,\"currency\":\"VND\"}"))).hasMessageContaining("positive");
    }

    private WorkflowCommandV1 command(UUID id, String type, String data) throws Exception {
        return new WorkflowCommandV1(id, type, 1, ORDER_ID, NOW, mapper.readTree(data));
    }

    private Payment payment(long amount) {
        return new Payment(UUID.randomUUID(), ORDER_ID, amount, "VND", UUID.randomUUID(), "txn",
                "https://pay", NOW);
    }
}
