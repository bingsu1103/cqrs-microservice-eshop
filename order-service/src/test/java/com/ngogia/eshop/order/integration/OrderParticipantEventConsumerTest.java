package com.ngogia.eshop.order.integration;

import com.ngogia.eshop.order.command.command.CompleteOrderCancellationCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentFailedCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentSucceededCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentRefundedCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentRecoveryRequiredCommand;
import com.ngogia.eshop.order.command.command.MarkStockReservedCommand;
import com.ngogia.eshop.order.command.command.StartOrderCancellationCommand;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderParticipantEventConsumerTest {
    private static final Instant NOW = Instant.parse("2026-11-07T09:00:00Z");
    private static final UUID ORDER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private final OrderIntegrationInboxRepository inbox = mock(OrderIntegrationInboxRepository.class);
    private final CommandGateway commands = mock(CommandGateway.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final OrderParticipantEventConsumer consumer = new OrderParticipantEventConsumer(
            inbox, commands, mapper, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void mapsStockCompletionAndRecordsInbox() throws Exception {
        UUID eventId = UUID.randomUUID();

        consumer.consume(event(eventId, "StockReservationCompleted", ""), "inventory.events");

        verify(commands).sendAndWait(new MarkStockReservedCommand(ORDER_ID, NOW));
        verify(inbox).save(any(OrderIntegrationInbox.class));
    }

    @Test
    void ignoresAlreadyProcessedEvent() throws Exception {
        UUID eventId = UUID.randomUUID();
        when(inbox.existsById(eventId)).thenReturn(true);

        consumer.consume(event(eventId, "StockReservationCompleted", ""), "inventory.events");

        verify(commands, never()).sendAndWait(any());
        verify(inbox, never()).save(any());
    }

    @Test
    void mapsPaymentFailureToFailureAndCompensationCommands() throws Exception {
        consumer.consume(event(UUID.randomUUID(), "PaymentFailed", ",\"reason\":\"declined\""),
                "payment.events");

        var ordered = inOrder(commands);
        ordered.verify(commands).sendAndWait(new MarkPaymentFailedCommand(ORDER_ID, "declined", NOW));
        ordered.verify(commands).sendAndWait(new StartOrderCancellationCommand(ORDER_ID, "declined", NOW));
    }

    @Test
    void mapsPendingPaymentUrl() throws Exception {
        consumer.consume(event(UUID.randomUUID(), "PaymentPending",
                ",\"paymentUrl\":\"https://sandbox.vnpayment.vn/pay\""), "payment.events");

        verify(commands).sendAndWait(new com.ngogia.eshop.order.command.command.MarkPaymentPendingCommand(
                ORDER_ID, "https://sandbox.vnpayment.vn/pay", NOW));
    }

    @Test
    void requiresPaymentReferenceAndRejectsUnknownEvent() {
        assertThatThrownBy(() -> consumer.consume(
                event(UUID.randomUUID(), "PaymentSucceeded", ""), "payment.events"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("paymentReference");

        assertThatThrownBy(() -> consumer.consume(
                event(UUID.randomUUID(), "SomethingElse", ""), "inventory.events"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported participant event");
        verify(inbox, never()).save(any());
    }

    @Test
    void mapsTerminalPaymentAndStockReleaseSignals() throws Exception {
        consumer.consume(event(UUID.randomUUID(), "PaymentSucceeded",
                ",\"paymentReference\":\"pay-1\""), "payment.events");
        consumer.consume(event(UUID.randomUUID(), "StockReleaseCompleted", ""), "inventory.events");

        verify(commands).sendAndWait(new MarkPaymentSucceededCommand(ORDER_ID, "pay-1", NOW));
        verify(commands).sendAndWait(new CompleteOrderCancellationCommand(ORDER_ID, NOW));
    }

    @Test
    void mapsPaymentRefundEvent() throws Exception {
        UUID refundId = UUID.randomUUID();
        consumer.consume(event(UUID.randomUUID(), "PaymentRefunded",
                ",\"refundId\":\"" + refundId + "\",\"amount\":50000,"
                        + "\"cumulativeRefundedAmount\":50000,\"fullyRefunded\":true,"
                        + "\"providerRefundId\":\"vnp-refund-1\""), "payment.events");

        verify(commands).sendAndWait(new MarkPaymentRefundedCommand(ORDER_ID, refundId, 50_000,
                50_000, true, "vnp-refund-1", NOW));
    }

    @Test
    void mapsLatePaymentToRecoveryCommand() throws Exception {
        consumer.consume(event(UUID.randomUUID(), "PaymentLateSucceeded",
                ",\"paymentReference\":\"late-pay-1\",\"reason\":\"late success\""),
                "payment.events");

        verify(commands).sendAndWait(new MarkPaymentRecoveryRequiredCommand(
                ORDER_ID, "late-pay-1", "late success", NOW));
    }

    @Test
    void ignoresGranularInventoryAuditEventWithoutOrderId() throws Exception {
        UUID eventId = UUID.randomUUID();
        String payload = "{\"eventId\":\"" + eventId + "\",\"eventType\":\"StockAdjusted\""
                + ",\"eventVersion\":1,\"aggregateId\":\"" + UUID.randomUUID() + "\""
                + ",\"correlationId\":\"" + UUID.randomUUID() + "\",\"occurredAt\":\"" + NOW
                + "\",\"data\":{\"skuId\":\"" + UUID.randomUUID() + "\"}}";

        consumer.consume(payload, "inventory.events");

        verify(commands, never()).sendAndWait(any());
        verify(inbox).save(any(OrderIntegrationInbox.class));
    }

    private String event(UUID eventId, String type, String extraData) {
        return "{\"eventId\":\"" + eventId + "\",\"eventType\":\"" + type
                + "\",\"eventVersion\":1,\"aggregateId\":\"" + ORDER_ID
                + "\",\"correlationId\":\"" + UUID.randomUUID() + "\",\"occurredAt\":\"" + NOW
                + "\",\"data\":{\"orderId\":\"" + ORDER_ID + "\"" + extraData + "}}";
    }
}
