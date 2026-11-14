package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.gateway.VnpayTransactionClient;
import com.ngogia.eshop.payment.gateway.VnpayTransactionResult;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import com.ngogia.eshop.payment.repository.RefundRepository;
import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.domain.RefundStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.UUID;

@Service
public class PaymentQueryService {
    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final VnpayTransactionClient vnpay;
    private final Clock clock;

    public PaymentQueryService(PaymentRepository payments, RefundRepository refunds,
                               VnpayTransactionClient vnpay, Clock clock) {
        this.payments = payments;
        this.refunds = refunds;
        this.vnpay = vnpay;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PaymentPageResponse list(PaymentStatus status, String provider, String search, int page, int size) {
        validatePage(page, size);
        Specification<Payment> filter = (root, query, builder) -> builder.conjunction();
        if (status != null) filter = filter.and((root, query, builder) -> builder.equal(root.get("status"), status));
        if (provider != null && !provider.isBlank()) filter = filter.and((root, query, builder) ->
                builder.equal(root.get("provider"), provider.strip().toUpperCase(java.util.Locale.ROOT)));
        if (search != null && !search.isBlank()) {
            String value = search.strip();
            String like = "%" + value.toLowerCase(java.util.Locale.ROOT) + "%";
            filter = filter.and((root, query, builder) -> {
                var text = builder.or(
                        builder.like(builder.lower(root.get("providerTxnRef")), like),
                        builder.like(builder.lower(root.get("providerPaymentId")), like));
                try {
                    UUID id = UUID.fromString(value);
                    return builder.or(text, builder.equal(root.get("id"), id), builder.equal(root.get("orderId"), id));
                } catch (IllegalArgumentException ignored) {
                    return text;
                }
            });
        }
        return page(filter, page, size);
    }

    @Transactional(readOnly = true)
    public PaymentPageResponse reconciliation(int olderThanMinutes, int page, int size) {
        validatePage(page, size);
        if (olderThanMinutes < 0 || olderThanMinutes > 10_080) {
            throw new IllegalArgumentException("Reconciliation age must be between 0 and 10080 minutes");
        }
        Instant cutoff = clock.instant().minusSeconds(olderThanMinutes * 60L);
        Specification<Payment> filter = (root, query, builder) -> builder.and(
                root.get("status").in(EnumSet.of(PaymentStatus.PENDING, PaymentStatus.REFUND_PENDING)),
                builder.lessThanOrEqualTo(root.get("updatedAt"), cutoff));
        return page(filter, page, size);
    }

    @Transactional(readOnly = true)
    public PaymentDetailResponse get(UUID paymentId) {
        Payment payment = payments.findById(paymentId).orElseThrow(() -> new PaymentNotFound(paymentId));
        var history = refunds.findByPaymentIdOrderByCreatedAtDesc(paymentId);
        long committed = history.stream()
                .filter(refund -> EnumSet.of(RefundStatus.PENDING, RefundStatus.SUCCEEDED).contains(refund.getStatus()))
                .mapToLong(com.ngogia.eshop.payment.domain.Refund::getAmount).sum();
        return new PaymentDetailResponse(PaymentSummaryResponse.from(payment), committed,
                Math.max(0, payment.getAmount() - committed), history.stream().map(RefundDetailResponse::from).toList());
    }

    private PaymentPageResponse page(Specification<Payment> filter, int page, int size) {
        var result = payments.findAll(filter,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt")));
        return new PaymentPageResponse(result.stream().map(PaymentSummaryResponse::from).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be non-negative and size must be between 1 and 100");
        }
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
