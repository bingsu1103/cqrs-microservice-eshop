package com.ngogia.eshop.inventory.integration;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface InventoryCommandInboxRepository extends JpaRepository<InventoryCommandInbox, UUID> {
}
