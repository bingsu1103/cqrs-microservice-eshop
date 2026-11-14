package com.ngogia.eshop.notification.service;

import com.ngogia.eshop.notification.domain.DeliveryStatus;
import com.ngogia.eshop.notification.domain.NotificationDelivery;
import java.time.Instant;
import java.util.UUID;

public record NotificationAdminResponse(UUID deliveryId, String eventType, String recipientEmail,
                                        String templateKey, int templateVersion, String subject,
                                        DeliveryStatus status, int attempts, Instant nextAttemptAt,
                                        String lastError, Instant createdAt, Instant sentAt, long version) {
    static NotificationAdminResponse from(NotificationDelivery delivery) {
        return new NotificationAdminResponse(delivery.getEventId(), delivery.getEventType(),
                masked(delivery.getRecipientEmail()), delivery.getTemplateKey(), delivery.getTemplateVersion(),
                delivery.getSubject(), delivery.getStatus(), delivery.getAttempts(), delivery.getNextAttemptAt(),
                delivery.getLastError(), delivery.getCreatedAt(), delivery.getSentAt(), delivery.getVersion());
    }

    private static String masked(String email) {
        int separator = email.indexOf('@');
        if (separator < 1) return "***";
        return email.charAt(0) + "***" + email.substring(separator);
    }
}
