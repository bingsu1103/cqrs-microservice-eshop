package com.ngogia.eshop.payment.service;

import java.util.List;

public record PaymentPageResponse(List<PaymentSummaryResponse> content, int page, int size,
                                  long totalElements, int totalPages) {
}
