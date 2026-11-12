package com.ngogia.eshop.order.command.event;

import java.time.Instant;
import java.util.UUID;

public record PaymentRecoveryRequiredEvent(UUID orderId, String paymentReference,
                                           String reason, Instant occurredAt) {
}
