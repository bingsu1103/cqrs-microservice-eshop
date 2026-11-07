package com.ngogia.eshop.order.integration;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OrderIntegrationInboxRepository extends JpaRepository<OrderIntegrationInbox, UUID> {
}
