package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Refund;
import com.ngogia.eshop.payment.domain.RefundStatus;
import com.ngogia.eshop.payment.gateway.VnpayTransactionClient;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.UUID;

@Service
public class RefundService {
    private final RefundLifecycle lifecycle;
    private final VnpayTransactionClient vnpay;
    private final Clock clock;

    public RefundService(RefundLifecycle lifecycle, VnpayTransactionClient vnpay, Clock clock) {
        this.lifecycle = lifecycle;
        this.vnpay = vnpay;
        this.clock = clock;
    }

    public Refund refund(UUID paymentId, long amount, String idempotencyKey, String reason, String actor) {
        var prepared = lifecycle.prepare(paymentId, amount, idempotencyKey, reason, actor);
        if (!prepared.created() && prepared.refund().getStatus() != RefundStatus.PENDING) {
            return prepared.refund();
        }
        var result = vnpay.refund(prepared.payment(), prepared.refund(), clock.instant());
        return lifecycle.apply(prepared.refund().getId(), result);
    }
}
