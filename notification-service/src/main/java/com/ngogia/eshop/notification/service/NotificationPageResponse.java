package com.ngogia.eshop.notification.service;

import java.util.List;

public record NotificationPageResponse(List<NotificationAdminResponse> content, int page, int size,
                                       long totalElements, int totalPages) {
}
