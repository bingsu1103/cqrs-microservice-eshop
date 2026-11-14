package com.ngogia.eshop.order.query.data;

import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderViewRepository extends MongoRepository<OrderView, UUID> {
    Optional<OrderView> findByOrderIdAndCustomerId(UUID orderId, String customerId);
    Page<OrderView> findAllByCustomerId(String customerId, Pageable pageable);
    Page<OrderView> findAllByCustomerIdAndStatusIn(String customerId, List<OrderStatus> statuses, Pageable pageable);
    List<OrderView> findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(OrderStatus status, Instant cutoff);
}
