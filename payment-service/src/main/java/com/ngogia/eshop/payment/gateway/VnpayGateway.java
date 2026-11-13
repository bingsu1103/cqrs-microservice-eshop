package com.ngogia.eshop.payment.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "eshop.payment.provider", havingValue = "VNPAY")
public class VnpayGateway implements PaymentGateway {
    private static final DateTimeFormatter VNPAY_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final String payUrl;
    private final String tmnCode;
    private final String hashSecret;
    private final String returnUrl;
    private final String clientIp;
    private final Duration timeout;

    public VnpayGateway(@Value("${eshop.vnpay.pay-url}") String payUrl,
                        @Value("${eshop.vnpay.tmn-code}") String tmnCode,
                        @Value("${eshop.vnpay.hash-secret}") String hashSecret,
                        @Value("${eshop.vnpay.return-url}") String returnUrl,
                        @Value("${eshop.vnpay.client-ip}") String clientIp,
                        @Value("${eshop.vnpay.payment-timeout}") Duration timeout) {
        this.payUrl = required(payUrl, "VNPay pay URL");
        this.tmnCode = required(tmnCode, "VNPay terminal code");
        this.hashSecret = required(hashSecret, "VNPay hash secret");
        this.returnUrl = required(returnUrl, "VNPay return URL");
        this.clientIp = required(clientIp, "VNPay client IP");
        this.timeout = timeout;
    }

    @Override
    public PaymentSession createSession(UUID paymentId, UUID orderId, long amount, String currency, Instant now) {
        if (!"VND".equals(currency)) throw new IllegalArgumentException("VNPay only supports VND");
        if (amount < 5_000) throw new IllegalArgumentException("VNPay amount must be at least 5000 VND");
        long providerAmount = Math.multiplyExact(amount, 100L);
        String txnRef = paymentId.toString().replace("-", "");
        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", tmnCode);
        params.put("vnp_Amount", Long.toString(providerAmount));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", "Thanh toan don hang " + orderId);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_IpAddr", clientIp);
        params.put("vnp_CreateDate", VNPAY_TIME.format(now));
        params.put("vnp_ExpireDate", VNPAY_TIME.format(now.plus(timeout)));
        String query = VnpaySigner.canonicalize(params);
        return new PaymentSession("VNPAY", txnRef, payUrl + "?" + query + "&vnp_SecureHash="
                + VnpaySigner.hmacSha512(hashSecret, query));
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required");
        return value;
    }
}
