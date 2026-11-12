package com.ngogia.eshop.payment.integration;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentWebhookInboxRepository extends JpaRepository<PaymentWebhookInbox, String> {
}
