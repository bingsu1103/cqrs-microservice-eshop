package com.ngogia.eshop.order.saga;

import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class OrderWorkflowDispatcher {
    private final OrderWorkflowOutboxRepository repository;
    private final ObjectMapper mapper;
    private final Clock clock;

    public OrderWorkflowDispatcher(OrderWorkflowOutboxRepository repository, ObjectMapper mapper, Clock clock) {
        this.repository = repository;
        this.mapper = mapper;
        this.clock = clock;
    }

    public void reserveStock(UUID orderId, List<OrderLineSnapshot> lines) {
        enqueue(orderId, WorkflowAction.RESERVE_STOCK, Map.of("orderId", orderId, "lines", lines));
    }

    public void createPayment(UUID orderId, long amount, String currency) {
        enqueue(orderId, WorkflowAction.CREATE_PAYMENT,
                Map.of("orderId", orderId, "amount", amount, "currency", currency));
    }

    public void confirmStock(UUID orderId) {
        enqueue(orderId, WorkflowAction.CONFIRM_STOCK, Map.of("orderId", orderId));
    }

    public void releaseStock(UUID orderId) {
        enqueue(orderId, WorkflowAction.RELEASE_STOCK, Map.of("orderId", orderId));
    }

    public void cancelPayment(UUID orderId) {
        enqueue(orderId, WorkflowAction.CANCEL_PAYMENT, Map.of("orderId", orderId));
    }

    private void enqueue(UUID orderId, WorkflowAction action, Object payload) {
        if (repository.existsByOrderIdAndAction(orderId, action)) return;
        try {
            repository.save(new OrderWorkflowOutbox(orderId, action, mapper.writeValueAsString(payload), clock.instant()));
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot serialize workflow action " + action, exception);
        }
    }
}
