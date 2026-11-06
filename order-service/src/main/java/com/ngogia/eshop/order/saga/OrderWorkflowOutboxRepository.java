package com.ngogia.eshop.order.saga;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OrderWorkflowOutboxRepository extends JpaRepository<OrderWorkflowOutbox, UUID> {
    boolean existsByOrderIdAndAction(UUID orderId, WorkflowAction action);
}
