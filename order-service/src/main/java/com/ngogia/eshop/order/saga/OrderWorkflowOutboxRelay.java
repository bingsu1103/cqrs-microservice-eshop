package com.ngogia.eshop.order.saga;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "eshop.workflow.relay.enabled", havingValue = "true")
public class OrderWorkflowOutboxRelay {
    private final OrderWorkflowOutboxRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final String inventoryTopic;
    private final String paymentTopic;

    public OrderWorkflowOutboxRelay(
            OrderWorkflowOutboxRepository repository,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            Clock clock,
            @Value("${eshop.workflow.relay.inventory-topic}") String inventoryTopic,
            @Value("${eshop.workflow.relay.payment-topic}") String paymentTopic) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.inventoryTopic = inventoryTopic;
        this.paymentTopic = paymentTopic;
    }

    @Scheduled(fixedDelayString = "${eshop.workflow.relay.fixed-delay:1000}")
    @Transactional
    public void publishPending() {
        Instant now = clock.instant();
        var commands = repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                WorkflowOutboxStatus.PENDING, now, PageRequest.of(0, 50));
        for (OrderWorkflowOutbox command : commands) {
            try {
                String payload = envelope(command);
                kafkaTemplate.send(topic(command.getAction()), command.getOrderId().toString(), payload)
                        .get(10, TimeUnit.SECONDS);
                command.markPublished(now);
            } catch (Exception exception) {
                command.markFailed(now, rootMessage(exception));
            }
        }
    }

    private String envelope(OrderWorkflowOutbox command) throws Exception {
        var message = new OrderWorkflowCommandV1(command.getId(), command.getAction().name(), 1,
                command.getOrderId(), command.getCreatedAt(), objectMapper.readTree(command.getPayload()));
        return objectMapper.writeValueAsString(message);
    }

    private String topic(WorkflowAction action) {
        return switch (action) {
            case RESERVE_STOCK, CONFIRM_STOCK, RELEASE_STOCK -> inventoryTopic;
            case CREATE_PAYMENT, CANCEL_PAYMENT -> paymentTopic;
        };
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) current = current.getCause();
        return current.getMessage();
    }
}
