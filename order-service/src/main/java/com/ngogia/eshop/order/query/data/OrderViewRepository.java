package com.ngogia.eshop.order.query.data;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;
import java.util.UUID;

public interface OrderViewRepository extends MongoRepository<OrderView, UUID> {
    Optional<OrderView> findByOrderIdAndCustomerId(UUID orderId, String customerId);
    Page<OrderView> findAllByCustomerId(String customerId, Pageable pageable);
}
