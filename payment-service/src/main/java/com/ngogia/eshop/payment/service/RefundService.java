package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Refund;
import com.ngogia.eshop.payment.domain.RefundStatus;
import com.ngogia.eshop.payment.gateway.BraintreeClient;
import com.ngogia.eshop.payment.gateway.VnpayTransactionClient;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

@Service
public class RefundService {
    private final RefundLifecycle lifecycle;
    private final VnpayTransactionClient vnpay;
    private final Optional<BraintreeClient> braintree;
    private final Clock clock;

    public RefundService(RefundLifecycle lifecycle, VnpayTransactionClient vnpay,
                         Optional<BraintreeClient> braintree, Clock clock) {
        this.lifecycle = lifecycle;
        this.vnpay = vnpay;
        this.braintree = braintree;
        this.clock = clock;
    }

    public Refund refund(UUID paymentId, long amount, String idempotencyKey, String reason, String actor) {
        var prepared = lifecycle.prepare(paymentId, amount, idempotencyKey, reason, actor);
        if (!prepared.created() && prepared.refund().getStatus() != RefundStatus.PENDING) {
            return prepared.refund();
        }
        return switch (prepared.payment().getProvider()) {
            case "VNPAY" -> refundWithVnpay(prepared);
            case "BRAINTREE" -> refundWithBraintree(prepared);
            default -> throw new RefundConflict("Refunds are not implemented for "
                    + prepared.payment().getProvider() + " payments");
        };
    }

    private Refund refundWithVnpay(RefundLifecycle.PreparedRefund prepared) {
        var result = vnpay.refund(prepared.payment(), prepared.refund(), clock.instant());
        return lifecycle.apply(prepared.refund().getId(), result);
    }

    private Refund refundWithBraintree(RefundLifecycle.PreparedRefund prepared) {
        BraintreeClient client = braintree.orElseThrow(() ->
                new RefundConflict("Braintree refund provider is not configured"));
        var result = client.refund(prepared.payment().getProviderPaymentId(),
                BigDecimal.valueOf(prepared.refund().getAmount()), prepared.refund().getProviderRequestId());
        return lifecycle.apply(prepared.refund().getId(), result);
    }
}
