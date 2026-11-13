package com.ngogia.eshop.notification.service;

import com.ngogia.eshop.notification.domain.RenderedNotification;
import com.ngogia.eshop.notification.integration.NotificationEventV1;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class NotificationTemplateRenderer {
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern ORDER_NUMBER = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    public RenderedNotification render(NotificationEventV1 event) {
        String recipient = requiredText(event.data(), "recipientEmail").toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(recipient).matches() || recipient.length() > 320) {
            throw new IllegalArgumentException("recipientEmail is invalid");
        }
        String orderNumber = requiredText(event.data(), "orderNumber");
        if (!ORDER_NUMBER.matcher(orderNumber).matches()) {
            throw new IllegalArgumentException("orderNumber is invalid");
        }
        return switch (event.eventType()) {
            case "OrderConfirmed" -> orderConfirmed(recipient, orderNumber);
            case "PaymentSucceeded" -> paymentSucceeded(recipient, orderNumber, event.data());
            case "OrderCancelled" -> orderCancelled(recipient, orderNumber, event.data());
            default -> throw new IllegalArgumentException("Unsupported notification event: " + event.eventType());
        };
    }

    private RenderedNotification orderConfirmed(String recipient, String orderNumber) {
        String subject = "Đơn hàng " + orderNumber + " đã được xác nhận";
        return rendered(recipient, "order-confirmed", subject,
                "Đơn hàng " + orderNumber + " của bạn đã được xác nhận.");
    }

    private RenderedNotification paymentSucceeded(String recipient, String orderNumber, JsonNode data) {
        long amount = requiredNonNegativeLong(data, "amount");
        String currency = requiredText(data, "currency");
        if (!currency.matches("[A-Z]{3}")) throw new IllegalArgumentException("currency is invalid");
        String message = "Thanh toán " + amount + " " + currency + " cho đơn hàng " + orderNumber
                + " đã thành công.";
        return rendered(recipient, "payment-succeeded", "Thanh toán đơn hàng " + orderNumber + " thành công",
                message);
    }

    private RenderedNotification orderCancelled(String recipient, String orderNumber, JsonNode data) {
        String reason = optionalText(data, "reason", "Không có lý do chi tiết");
        String message = "Đơn hàng " + orderNumber + " đã bị hủy. Lý do: " + reason;
        return rendered(recipient, "order-cancelled", "Đơn hàng " + orderNumber + " đã bị hủy", message);
    }

    private RenderedNotification rendered(String recipient, String key, String subject, String text) {
        String html = "<html><body><p>" + escapeHtml(text) + "</p></body></html>";
        return new RenderedNotification(recipient, key, 1, subject, text, html);
    }

    private static String requiredText(JsonNode data, String field) {
        JsonNode value = data == null ? null : data.get(field);
        if (value == null || !value.isString() || value.asString().isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.asString().strip();
    }

    private static String optionalText(JsonNode data, String field, String fallback) {
        JsonNode value = data == null ? null : data.get(field);
        return value == null || !value.isString() || value.asString().isBlank()
                ? fallback : value.asString().strip();
    }

    private static long requiredNonNegativeLong(JsonNode data, String field) {
        JsonNode value = data == null ? null : data.get(field);
        if (value == null || !value.isIntegralNumber() || value.asLong() < 0) {
            throw new IllegalArgumentException(field + " must be non-negative");
        }
        return value.asLong();
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
