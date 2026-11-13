package com.ngogia.eshop.notification.domain;

public record RenderedNotification(String recipientEmail, String templateKey, int templateVersion,
                                   String subject, String textBody, String htmlBody) {
    public RenderedNotification {
        if (recipientEmail == null || recipientEmail.isBlank() || templateKey == null || templateKey.isBlank()
                || templateVersion < 1 || subject == null || subject.isBlank()
                || textBody == null || textBody.isBlank() || htmlBody == null || htmlBody.isBlank()) {
            throw new IllegalArgumentException("Rendered notification fields are required");
        }
    }
}
