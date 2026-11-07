package com.ngogia.eshop.order.saga;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderWorkflowOutboxRelayTest {
    private static final Instant NOW = Instant.parse("2026-11-07T08:00:00Z");
    private static final String INVENTORY_TOPIC = "eshop.inventory.commands.v1";
    private static final String PAYMENT_TOPIC = "eshop.payment.commands.v1";

    @Test
    void publishesVersionedInventoryCommandEnvelope() throws Exception {
        OrderWorkflowOutboxRepository repository = mock(OrderWorkflowOutboxRepository.class);
        @SuppressWarnings("unchecked") KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        ObjectMapper mapper = new ObjectMapper();
        UUID orderId = UUID.randomUUID();
        OrderWorkflowOutbox command = new OrderWorkflowOutbox(
                orderId, WorkflowAction.RESERVE_STOCK, "{\"orderId\":\"" + orderId + "\"}", NOW);
        when(repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                eq(WorkflowOutboxStatus.PENDING), eq(NOW), any(Pageable.class))).thenReturn(List.of(command));
        when(kafka.send(eq(INVENTORY_TOPIC), eq(orderId.toString()), any(String.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        relay(repository, kafka, mapper).publishPending();

        assertThat(command.getStatus()).isEqualTo(WorkflowOutboxStatus.PUBLISHED);
        assertThat(command.getPublishedAt()).isEqualTo(NOW);
        String envelope = mapper.writeValueAsString(new OrderWorkflowCommandV1(
                command.getId(), "RESERVE_STOCK", 1, orderId, NOW, mapper.readTree(command.getPayload())));
        org.mockito.Mockito.verify(kafka).send(INVENTORY_TOPIC, orderId.toString(), envelope);
    }

    @Test
    void routesPaymentCommandAndSchedulesRetryOnKafkaFailure() {
        OrderWorkflowOutboxRepository repository = mock(OrderWorkflowOutboxRepository.class);
        @SuppressWarnings("unchecked") KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        UUID orderId = UUID.randomUUID();
        OrderWorkflowOutbox command = new OrderWorkflowOutbox(
                orderId, WorkflowAction.CREATE_PAYMENT, "{}", NOW);
        when(repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                eq(WorkflowOutboxStatus.PENDING), eq(NOW), any(Pageable.class))).thenReturn(List.of(command));
        var failed = new CompletableFuture<org.springframework.kafka.support.SendResult<String, String>>();
        failed.completeExceptionally(new IllegalStateException("outer", new RuntimeException("broker down")));
        when(kafka.send(eq(PAYMENT_TOPIC), eq(orderId.toString()), any(String.class))).thenReturn(failed);

        relay(repository, kafka, new ObjectMapper()).publishPending();

        assertThat(command.getStatus()).isEqualTo(WorkflowOutboxStatus.PENDING);
        assertThat(command.getAttempts()).isEqualTo(1);
        assertThat(command.getAvailableAt()).isEqualTo(NOW.plusSeconds(2));
        assertThat(command.getLastError()).isEqualTo("broker down");
    }

    @Test
    void movesPermanentlyFailingCommandToDeadStateAndBoundsErrorLength() {
        OrderWorkflowOutbox command = new OrderWorkflowOutbox(
                UUID.randomUUID(), WorkflowAction.RELEASE_STOCK, "{}", NOW);

        for (int attempt = 0; attempt < 10; attempt++) {
            command.markFailed(NOW, "x".repeat(1_100));
        }

        assertThat(command.getStatus()).isEqualTo(WorkflowOutboxStatus.DEAD);
        assertThat(command.getAttempts()).isEqualTo(10);
        assertThat(command.getLastError()).hasSize(1_000);
    }

    private OrderWorkflowOutboxRelay relay(OrderWorkflowOutboxRepository repository,
                                            KafkaTemplate<String, String> kafka,
                                            ObjectMapper mapper) {
        return new OrderWorkflowOutboxRelay(repository, kafka, mapper,
                Clock.fixed(NOW, ZoneOffset.UTC), INVENTORY_TOPIC, PAYMENT_TOPIC);
    }
}
