package com.ngogia.eshop.payment.integration;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PaymentCommandInboxRepository extends JpaRepository<PaymentCommandInbox, UUID> {
}
