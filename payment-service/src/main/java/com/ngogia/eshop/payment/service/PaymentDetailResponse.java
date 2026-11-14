package com.ngogia.eshop.payment.service;

import java.util.List;

public record PaymentDetailResponse(PaymentSummaryResponse payment, long committedRefundAmount,
                                    long refundableAmount, List<RefundDetailResponse> refunds) {
}
