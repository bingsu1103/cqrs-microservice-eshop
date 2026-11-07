package com.ngogia.eshop.order.saga;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OrderWorkflowOutboxRepository extends JpaRepository<OrderWorkflowOutbox, UUID> {
    boolean existsByOrderIdAndAction(UUID orderId, WorkflowAction action);

    List<OrderWorkflowOutbox> findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
            WorkflowOutboxStatus status, Instant availableAt, Pageable pageable);
}
