package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.event.PaymentIntegrationEventV1;
import com.ngogia.eshop.payment.event.PaymentOutboxService;
import com.ngogia.eshop.payment.gateway.VnpaySigner;
import com.ngogia.eshop.payment.integration.PaymentWebhookInbox;
import com.ngogia.eshop.payment.integration.PaymentWebhookInboxRepository;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

@Service
public class VnpayIpnService {
    private final PaymentRepository payments;
    private final PaymentWebhookInboxRepository inbox;
    private final PaymentOutboxService outbox;
    private final Clock clock;
    private final String tmnCode;
    private final String hashSecret;

    public VnpayIpnService(PaymentRepository payments, PaymentWebhookInboxRepository inbox,
                           PaymentOutboxService outbox, Clock clock,
                           @Value("${eshop.vnpay.tmn-code}") String tmnCode,
                           @Value("${eshop.vnpay.hash-secret}") String hashSecret) {
        this.payments = payments;
        this.inbox = inbox;
        this.outbox = outbox;
        this.clock = clock;
        this.tmnCode = tmnCode;
        this.hashSecret = hashSecret;
    }

    @Transactional
    public VnpayIpnResult process(Map<String, String> parameters) {
        if (parameters == null || parameters.isEmpty()) return result("99", "Invalid request");
        if (!VnpaySigner.verify(parameters, hashSecret)
                || !tmnCode.equals(parameters.get("vnp_TmnCode"))) {
            return result("97", "Invalid signature");
        }

        String txnRef = parameters.get("vnp_TxnRef");
        if (txnRef == null || txnRef.isBlank()) return result("99", "Invalid request");
        Payment payment = payments.findByProviderTxnRef(txnRef).orElse(null);
        if (payment == null) return result("01", "Order not found");
        if (!"VNPAY".equals(payment.getProvider())) return result("01", "Order not found");
        if (!validAmount(parameters.get("vnp_Amount"), payment.getAmount())) {
            return result("04", "Invalid amount");
        }

        String payloadHash = sha256(VnpaySigner.canonicalize(parameters));
        if (inbox.existsById(payloadHash)) {
            return result("02", "Order already confirmed");
        }

        Instant now = clock.instant();
        String transactionNo = parameters.get("vnp_TransactionNo");
        String responseCode = parameters.get("vnp_ResponseCode");
        String transactionStatus = parameters.get("vnp_TransactionStatus");
        boolean success = "00".equals(responseCode) && "00".equals(transactionStatus)
                && transactionNo != null && !transactionNo.isBlank();
        if (payment.getStatus() == PaymentStatus.CANCELLED) {
            if (success) {
                payment.succeedAfterCancellation(transactionNo, now);
                outbox.append(event("PaymentLateSucceeded", payment, now,
                        Map.of("orderId", payment.getOrderId(), "paymentReference", transactionNo,
                                "reason", "VNPay success arrived after local cancellation")));
            }
            inbox.save(new PaymentWebhookInbox(payloadHash, txnRef, now));
            return result("00", "Confirm Success");
        }
        if (payment.getStatus() != PaymentStatus.PENDING) {
            return result("02", "Order already confirmed");
        }
        if (success) {
            payment.succeed(transactionNo, now);
            outbox.append(event("PaymentSucceeded", payment, now,
                    Map.of("orderId", payment.getOrderId(), "paymentReference", transactionNo)));
        } else {
            String failureCode = responseCode == null || responseCode.isBlank() ? "UNKNOWN" : responseCode;
            payment.fail(failureCode, now);
            outbox.append(event("PaymentFailed", payment, now,
                    Map.of("orderId", payment.getOrderId(), "reason", "VNPAY response code " + failureCode)));
        }
        inbox.save(new PaymentWebhookInbox(payloadHash, txnRef, now));
        return result("00", "Confirm Success");
    }

    private PaymentIntegrationEventV1 event(String type, Payment payment, Instant now, Map<String, Object> data) {
        return new PaymentIntegrationEventV1(UUID.randomUUID(), type, 1, payment.getId(),
                payment.getIdempotencyKey(), now, data);
    }

    private static boolean validAmount(String supplied, long expected) {
        try {
            return supplied != null && Long.parseLong(supplied) == Math.multiplyExact(expected, 100L);
        } catch (NumberFormatException | ArithmeticException exception) {
            return false;
        }
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot hash VNPay IPN payload", exception);
        }
    }

    private static VnpayIpnResult result(String code, String message) {
        return new VnpayIpnResult(code, message);
    }
}
