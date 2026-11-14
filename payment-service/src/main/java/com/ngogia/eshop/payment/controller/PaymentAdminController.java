package com.ngogia.eshop.payment.controller;

import com.ngogia.eshop.payment.gateway.VnpayTransactionResult;
import com.ngogia.eshop.payment.service.PaymentQueryService;
import com.ngogia.eshop.payment.service.RefundService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.service.PaymentDetailResponse;
import com.ngogia.eshop.payment.service.PaymentPageResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/payments")
public class PaymentAdminController {
    private final RefundService refunds;
    private final PaymentQueryService queries;

    public PaymentAdminController(RefundService refunds, PaymentQueryService queries) {
        this.refunds = refunds;
        this.queries = queries;
    }

    @PostMapping("/{paymentId}/refunds")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RefundResponse refund(@AuthenticationPrincipal Jwt jwt,
                                 @PathVariable UUID paymentId,
                                 @RequestHeader("Idempotency-Key") String idempotencyKey,
                                 @Valid @RequestBody CreateRefundRequest request) {
        if (idempotencyKey.isBlank() || idempotencyKey.length() > 128) {
            throw new IllegalArgumentException("Idempotency-Key must contain 1 to 128 characters");
        }
        return RefundResponse.from(refunds.refund(paymentId, request.amount(), idempotencyKey,
                request.reason(), jwt.getSubject()));
    }

    @PostMapping("/{paymentId}/provider-query")
    public VnpayTransactionResult queryProvider(@PathVariable UUID paymentId) {
        return queries.queryProvider(paymentId);
    }

    @GetMapping
    public PaymentPageResponse payments(@RequestParam(required = false) PaymentStatus status,
                                        @RequestParam(required = false) String provider,
                                        @RequestParam(name = "q", required = false) String search,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return queries.list(status, provider, search, page, size);
    }

    @GetMapping("/{paymentId}")
    public PaymentDetailResponse payment(@PathVariable UUID paymentId) {
        return queries.get(paymentId);
    }

    @GetMapping("/reconciliation")
    public PaymentPageResponse reconciliation(@RequestParam(defaultValue = "5") int olderThanMinutes,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return queries.reconciliation(olderThanMinutes, page, size);
    }
}
