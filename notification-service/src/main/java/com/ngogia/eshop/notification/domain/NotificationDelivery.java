package com.ngogia.eshop.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_delivery")
public class NotificationDelivery {
    @Id
    @Column(name = "event_id")
    private UUID eventId;
    @Column(name = "event_type", nullable = false, updatable = false)
    private String eventType;
    @Column(name = "recipient_email", nullable = false, updatable = false)
    private String recipientEmail;
    @Column(name = "template_key", nullable = false, updatable = false)
    private String templateKey;
    @Column(name = "template_version", nullable = false, updatable = false)
    private int templateVersion;
    @Column(nullable = false, updatable = false)
    private String subject;
    @Column(name = "text_body", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String textBody;
    @Column(name = "html_body", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String htmlBody;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryStatus status;
    @Column(nullable = false)
    private int attempts;
    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;
    @Column(name = "last_error")
    private String lastError;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "sent_at")
    private Instant sentAt;
    @Version
    @Column(nullable = false)
    private long version;

    protected NotificationDelivery() {
    }

    public NotificationDelivery(UUID eventId, String eventType, RenderedNotification rendered, Instant now) {
        if (eventId == null || eventType == null || eventType.isBlank() || rendered == null || now == null) {
            throw new IllegalArgumentException("Notification delivery fields are required");
        }
        this.eventId = eventId;
        this.eventType = eventType;
        this.recipientEmail = rendered.recipientEmail();
        this.templateKey = rendered.templateKey();
        this.templateVersion = rendered.templateVersion();
        this.subject = rendered.subject();
        this.textBody = rendered.textBody();
        this.htmlBody = rendered.htmlBody();
        this.status = DeliveryStatus.PENDING;
        this.nextAttemptAt = now;
        this.createdAt = now;
    }

    public void markSent(Instant now) {
        if (status != DeliveryStatus.PENDING) return;
        attempts++;
        status = DeliveryStatus.SENT;
        sentAt = now;
        lastError = null;
    }

    public void markFailed(Instant now, String error, int maxAttempts, Duration baseDelay) {
        if (status != DeliveryStatus.PENDING) return;
        if (maxAttempts < 1 || baseDelay == null || baseDelay.isNegative() || baseDelay.isZero()) {
            throw new IllegalArgumentException("Retry policy is invalid");
        }
        attempts++;
        lastError = truncate(error);
        if (attempts >= maxAttempts) {
            status = DeliveryStatus.DEAD;
        } else {
            long multiplier = 1L << Math.min(attempts - 1, 10);
            nextAttemptAt = now.plus(baseDelay.multipliedBy(multiplier));
        }
    }

    public void retryDead(Instant now) {
        if (status != DeliveryStatus.DEAD) throw new IllegalStateException("Only a dead delivery can be retried");
        status = DeliveryStatus.PENDING;
        attempts = 0;
        nextAttemptAt = now;
    }

    private String truncate(String error) {
        String value = error == null || error.isBlank() ? "Unknown delivery error" : error.strip();
        return value.length() <= 1000 ? value : value.substring(0, 1000);
    }

    public UUID getEventId() { return eventId; }
    public String getEventType() { return eventType; }
    public String getRecipientEmail() { return recipientEmail; }
    public String getTemplateKey() { return templateKey; }
    public int getTemplateVersion() { return templateVersion; }
    public String getSubject() { return subject; }
    public String getTextBody() { return textBody; }
    public String getHtmlBody() { return htmlBody; }
    public DeliveryStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getLastError() { return lastError; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
    public long getVersion() { return version; }
}
