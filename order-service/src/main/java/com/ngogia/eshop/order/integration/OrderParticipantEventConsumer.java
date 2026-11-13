package com.ngogia.eshop.order.integration;

import com.ngogia.eshop.order.command.command.CompleteOrderCancellationCommand;
import com.ngogia.eshop.order.command.command.ConfirmOrderCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentFailedCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentPendingCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentRefundedCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentRecoveryRequiredCommand;
import com.ngogia.eshop.order.command.command.MarkPaymentSucceededCommand;
import com.ngogia.eshop.order.command.command.MarkStockReservedCommand;
import com.ngogia.eshop.order.command.command.StartOrderCancellationCommand;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "eshop.integration.consumer.enabled", havingValue = "true")
public class OrderParticipantEventConsumer {
    private final OrderIntegrationInboxRepository inbox;
    private final CommandGateway commandGateway;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public OrderParticipantEventConsumer(OrderIntegrationInboxRepository inbox, CommandGateway commandGateway,
                                         ObjectMapper objectMapper, Clock clock) {
        this.inbox = inbox;
        this.commandGateway = commandGateway;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @KafkaListener(topics = {
            "${eshop.integration.consumer.inventory-topic}",
            "${eshop.integration.consumer.payment-topic}"
    }, groupId = "${eshop.integration.consumer.group-id:order-service-v1}")
    @Transactional
    public void consume(String payload, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) throws Exception {
        ParticipantEventV1 event = objectMapper.readValue(payload, ParticipantEventV1.class);
        validateEnvelope(event);
        if (inbox.existsById(event.eventId())) return;

        dispatch(event);
        inbox.save(new OrderIntegrationInbox(event.eventId(), topic, event.eventType(), clock.instant()));
    }

    private void dispatch(ParticipantEventV1 event) {
        if (switch (event.eventType()) {
            case "StockReserved", "StockReleased", "StockConfirmed", "StockAdjusted" -> true;
            default -> false;
        }) {
            return;
        }
        UUID orderId = orderId(event);
        Instant occurredAt = event.occurredAt();
        switch (event.eventType()) {
            case "StockReservationCompleted" ->
                    commandGateway.sendAndWait(new MarkStockReservedCommand(orderId, occurredAt));
            case "StockReservationRejected" -> {
                commandGateway.sendAndWait(new StartOrderCancellationCommand(
                        orderId, text(event.data(), "reason", "Stock reservation rejected"), occurredAt));
                commandGateway.sendAndWait(new CompleteOrderCancellationCommand(orderId, occurredAt));
            }
            case "PaymentPending" ->
                    commandGateway.sendAndWait(new MarkPaymentPendingCommand(
                            orderId, requiredText(event.data(), "paymentUrl"), occurredAt));
            case "PaymentSucceeded" -> commandGateway.sendAndWait(new MarkPaymentSucceededCommand(
                    orderId, requiredText(event.data(), "paymentReference"), occurredAt));
            case "PaymentFailed" -> {
                String reason = text(event.data(), "reason", "Payment failed");
                commandGateway.sendAndWait(new MarkPaymentFailedCommand(orderId, reason, occurredAt));
                commandGateway.sendAndWait(new StartOrderCancellationCommand(orderId, reason, occurredAt));
            }
            case "PaymentRefunded" -> commandGateway.sendAndWait(new MarkPaymentRefundedCommand(
                    orderId, requiredUuid(event.data(), "refundId"), requiredLong(event.data(), "amount"),
                    requiredLong(event.data(), "cumulativeRefundedAmount"),
                    requiredBoolean(event.data(), "fullyRefunded"),
                    requiredText(event.data(), "providerRefundId"), occurredAt));
            case "PaymentLateSucceeded" -> commandGateway.sendAndWait(new MarkPaymentRecoveryRequiredCommand(
                    orderId, requiredText(event.data(), "paymentReference"),
                    text(event.data(), "reason", "Payment succeeded after cancellation"), occurredAt));
            case "StockConfirmationCompleted" ->
                    commandGateway.sendAndWait(new ConfirmOrderCommand(orderId, occurredAt));
            case "StockReleaseCompleted" ->
                    commandGateway.sendAndWait(new CompleteOrderCancellationCommand(orderId, occurredAt));
            case "PaymentCancellationCompleted" -> {
                // Stock release completion is the terminal compensation signal.
            }
            default -> throw new IllegalArgumentException("Unsupported participant event: " + event.eventType());
        }
    }

    private static void validateEnvelope(ParticipantEventV1 event) {
        if (event.eventId() == null || event.eventType() == null || event.eventType().isBlank()
                || event.eventVersion() != 1 || event.occurredAt() == null || event.data() == null) {
            throw new IllegalArgumentException("Invalid participant event envelope");
        }
    }

    private static UUID orderId(ParticipantEventV1 event) {
        JsonNode value = event.data().get("orderId");
        if (value == null || !value.isString()) {
            throw new IllegalArgumentException("Participant event must contain orderId");
        }
        return UUID.fromString(value.asString());
    }

    private static String requiredText(JsonNode data, String field) {
        JsonNode value = data.get(field);
        if (value == null || !value.isString() || value.asString().isBlank()) {
            throw new IllegalArgumentException("Participant event must contain " + field);
        }
        return value.asString();
    }

    private static String text(JsonNode data, String field, String fallback) {
        JsonNode value = data.get(field);
        return value == null || !value.isString() || value.asString().isBlank() ? fallback : value.asString();
    }

    private static long requiredLong(JsonNode data, String field) {
        JsonNode value = data.get(field);
        if (value == null || !value.isIntegralNumber() || value.asLong() <= 0) {
            throw new IllegalArgumentException("Participant event must contain positive " + field);
        }
        return value.asLong();
    }

    private static boolean requiredBoolean(JsonNode data, String field) {
        JsonNode value = data.get(field);
        if (value == null || !value.isBoolean()) {
            throw new IllegalArgumentException("Participant event must contain boolean " + field);
        }
        return value.asBoolean();
    }

    private static UUID requiredUuid(JsonNode data, String field) {
        return UUID.fromString(requiredText(data, field));
    }
}
