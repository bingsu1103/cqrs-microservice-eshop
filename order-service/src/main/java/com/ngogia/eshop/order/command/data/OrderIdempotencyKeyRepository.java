package com.ngogia.eshop.order.command.data;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrderIdempotencyKeyRepository
        extends JpaRepository<OrderIdempotencyKey, OrderIdempotencyKey.Key> {
    Optional<OrderIdempotencyKey> findByCustomerIdAndIdempotencyKey(String customerId, String idempotencyKey);
}
