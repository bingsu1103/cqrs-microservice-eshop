package com.ngogia.eshop.payment.gateway;

public record VnpayTransactionResult(String responseId, String responseCode, String message,
                                     String transactionStatus, String transactionNo,
                                     String transactionType) {
    public boolean accepted() {
        return "00".equals(responseCode);
    }
}
