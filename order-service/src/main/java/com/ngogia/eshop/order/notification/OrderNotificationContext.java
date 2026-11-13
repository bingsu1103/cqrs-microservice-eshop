package com.ngogia.eshop.order.notification;

import com.ngogia.eshop.order.command.event.OrderPlacedEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "order_notification_context")
public class OrderNotificationContext {
    @Id
    @Column(name = "order_id")
    private UUID orderId;
    @Column(name = "order_number", nullable = false, updatable = false)
    private String orderNumber;
    @Column(name = "recipient_email", nullable = false, updatable = false)
    private String recipientEmail;
    @Column(name = "total_amount", nullable = false, updatable = false)
    private long totalAmount;
    @Column(nullable = false, updatable = false)
    private String currency;
    @Column(name = "cancellation_reason")
    private String cancellationReason;

    protected OrderNotificationContext() {
    }

    public OrderNotificationContext(OrderPlacedEvent event) {
        this.orderId = event.orderId();
        this.orderNumber = event.orderNumber();
        this.recipientEmail = event.recipientEmail();
        this.totalAmount = event.totalAmount();
        this.currency = event.currency();
    }

    public void recordCancellationReason(String reason) {
        cancellationReason = reason;
    }

    public UUID getOrderId() { return orderId; }
    public String getOrderNumber() { return orderNumber; }
    public String getRecipientEmail() { return recipientEmail; }
    public long getTotalAmount() { return totalAmount; }
    public String getCurrency() { return currency; }
    public String getCancellationReason() { return cancellationReason; }
}
