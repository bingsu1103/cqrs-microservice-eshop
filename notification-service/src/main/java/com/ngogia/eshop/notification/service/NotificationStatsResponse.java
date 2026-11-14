package com.ngogia.eshop.notification.service;

public record NotificationStatsResponse(long pending, long sentLast24Hours, long dead) {
}
