package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.event.PaymentIntegrationEventV1;
import com.ngogia.eshop.payment.event.PaymentOutboxService;
import com.ngogia.eshop.payment.gateway.PaymentGateway;
import com.ngogia.eshop.payment.integration.PaymentCommandInbox;
import com.ngogia.eshop.payment.integration.PaymentCommandInboxRepository;
import com.ngogia.eshop.payment.integration.WorkflowCommandV1;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentWorkflowService {
    private final PaymentRepository payments;
    private final PaymentCommandInboxRepository inbox;
    private final PaymentGateway gateway;
    private final PaymentOutboxService outbox;
    private final Clock clock;

    public PaymentWorkflowService(PaymentRepository payments, PaymentCommandInboxRepository inbox,
                                  PaymentGateway gateway, PaymentOutboxService outbox, Clock clock) {
        this.payments = payments;
        this.inbox = inbox;
        this.gateway = gateway;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public void handle(WorkflowCommandV1 command) {
        validate(command);
        if (inbox.existsById(command.commandId())) return;
        switch (command.commandType()) {
            case "CREATE_PAYMENT" -> create(command);
            case "CANCEL_PAYMENT" -> cancel(command);
            default -> throw new IllegalArgumentException("Unsupported payment workflow command: "
                    + command.commandType());
        }
        inbox.save(new PaymentCommandInbox(command.commandId(), command.commandType(), command.orderId(),
                clock.instant()));
    }

    private void create(WorkflowCommandV1 command) {
        long amount = requiredLong(command.data(), "amount");
        String currency = requiredText(command.data(), "currency");
        var existing = payments.findByOrderId(command.orderId());
        if (existing.isPresent()) {
            Payment payment = existing.get();
            if (payment.getAmount() != amount || !payment.getCurrency().equals(currency)) {
                throw new IllegalStateException("Order already has a payment with different terms");
            }
            return;
        }

        UUID paymentId = UUID.randomUUID();
        Instant now = clock.instant();
        var session = gateway.createSession(paymentId, command.orderId(), amount, currency, now);
        Payment payment = new Payment(paymentId, command.orderId(), amount, currency, command.commandId(),
                session.provider(),
                session.providerTransactionReference(), session.paymentUrl(), now);
        payments.save(payment);
        outbox.append(event("PaymentPending", payment, command.commandId(), now,
                Map.of("orderId", payment.getOrderId(), "paymentUrl", payment.getPaymentUrl())));
    }

    private void cancel(WorkflowCommandV1 command) {
        Payment payment = payments.findByOrderId(command.orderId())
                .orElseThrow(() -> new IllegalArgumentException("Payment not found for order " + command.orderId()));
        payment.cancel(clock.instant());
        outbox.append(event("PaymentCancellationCompleted", payment, command.commandId(), clock.instant(),
                Map.of("orderId", payment.getOrderId())));
    }

    private PaymentIntegrationEventV1 event(String type, Payment payment, UUID correlationId, Instant now,
                                            Map<String, Object> data) {
        return new PaymentIntegrationEventV1(UUID.randomUUID(), type, 1, payment.getId(), correlationId, now, data);
    }

    private static void validate(WorkflowCommandV1 command) {
        if (command == null || command.commandId() == null || command.orderId() == null
                || command.commandType() == null || command.commandType().isBlank()
                || command.commandVersion() != 1 || command.data() == null) {
            throw new IllegalArgumentException("Invalid payment workflow command envelope");
        }
    }

    private static long requiredLong(JsonNode data, String field) {
        JsonNode value = data.get(field);
        if (value == null || !value.isIntegralNumber() || value.asLong() <= 0) {
            throw new IllegalArgumentException(field + " must be a positive integer");
        }
        return value.asLong();
    }

    private static String requiredText(JsonNode data, String field) {
        JsonNode value = data.get(field);
        if (value == null || !value.isString() || value.asString().isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.asString();
    }
}
