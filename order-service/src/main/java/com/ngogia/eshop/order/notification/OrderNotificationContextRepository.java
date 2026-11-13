package com.ngogia.eshop.order.notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OrderNotificationContextRepository extends JpaRepository<OrderNotificationContext, UUID> {
}
