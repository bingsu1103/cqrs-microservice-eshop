package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.gateway.VnpayTransactionClient;
import com.ngogia.eshop.payment.gateway.VnpayTransactionResult;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.UUID;

@Service
public class PaymentQueryService {
    private final PaymentRepository payments;
    private final VnpayTransactionClient vnpay;
    private final Clock clock;

    public PaymentQueryService(PaymentRepository payments, VnpayTransactionClient vnpay, Clock clock) {
        this.payments = payments;
        this.vnpay = vnpay;
        this.clock = clock;
    }

    public VnpayTransactionResult queryProvider(UUID paymentId) {
        var payment = payments.findById(paymentId).orElseThrow(() -> new PaymentNotFound(paymentId));
        if (!"VNPAY".equals(payment.getProvider())) {
            throw new IllegalArgumentException("Provider query is currently available for VNPay payments only");
        }
        String requestId = UUID.randomUUID().toString().replace("-", "");
        return vnpay.query(payment, requestId, clock.instant());
    }
}
