package com.ngogia.eshop.payment.gateway;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.Refund;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.HttpClientErrorException;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Component
public class VnpayTransactionClient {
    private static final DateTimeFormatter VNPAY_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final RestClient client;
    private final String tmnCode;
    private final String hashSecret;
    private final String serverIp;
    private final CircuitBreaker circuitBreaker;

    public VnpayTransactionClient(@Qualifier("vnpayRestClient") RestClient client,
                                  @Value("${eshop.vnpay.tmn-code}") String tmnCode,
                                  @Value("${eshop.vnpay.hash-secret}") String hashSecret,
                                  @Value("${eshop.vnpay.client-ip}") String serverIp,
                                  CircuitBreakerRegistry circuitBreakers) {
        this.client = client;
        this.tmnCode = tmnCode;
        this.hashSecret = hashSecret;
        this.serverIp = serverIp;
        this.circuitBreaker = circuitBreakers.circuitBreaker("vnpayProvider");
    }

    public VnpayTransactionResult query(Payment payment, String requestId, Instant now) {
        Map<String, String> request = base(requestId, "querydr");
        request.put("vnp_TxnRef", payment.getProviderTxnRef());
        request.put("vnp_TransactionDate", time(payment.getCreatedAt()));
        request.put("vnp_CreateDate", time(now));
        request.put("vnp_IpAddr", serverIp);
        request.put("vnp_OrderInfo", "Truy van giao dich " + payment.getOrderId());
        request.put("vnp_SecureHash", sign(List.of("vnp_RequestId", "vnp_Version", "vnp_Command",
                "vnp_TmnCode", "vnp_TxnRef", "vnp_TransactionDate", "vnp_CreateDate", "vnp_IpAddr",
                "vnp_OrderInfo"), request));
        return execute(() -> exchange(request, true, payment.getProviderTxnRef(), payment.getAmount(), null));
    }

    public VnpayTransactionResult refund(Payment payment, Refund refund, Instant now) {
        Map<String, String> request = base(refund.getProviderRequestId(), "refund");
        request.put("vnp_TransactionType", refund.getTransactionType());
        request.put("vnp_TxnRef", payment.getProviderTxnRef());
        request.put("vnp_Amount", Long.toString(Math.multiplyExact(refund.getAmount(), 100L)));
        request.put("vnp_TransactionNo", value(payment.getProviderPaymentId()));
        request.put("vnp_TransactionDate", time(payment.getCreatedAt()));
        request.put("vnp_CreateBy", providerActor(refund.getCreatedBy()));
        request.put("vnp_CreateDate", time(now));
        request.put("vnp_IpAddr", serverIp);
        request.put("vnp_OrderInfo", refund.getReason());
        request.put("vnp_SecureHash", sign(List.of("vnp_RequestId", "vnp_Version", "vnp_Command",
                "vnp_TmnCode", "vnp_TransactionType", "vnp_TxnRef", "vnp_Amount", "vnp_TransactionNo",
                "vnp_TransactionDate", "vnp_CreateBy", "vnp_CreateDate", "vnp_IpAddr", "vnp_OrderInfo"),
                request));
        return execute(() -> exchange(request, false, payment.getProviderTxnRef(), refund.getAmount(),
                refund.getTransactionType()));
    }

    private VnpayTransactionResult execute(Supplier<VnpayTransactionResult> operation) {
        try {
            return circuitBreaker.executeSupplier(operation);
        } catch (PaymentProviderException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new PaymentProviderException("VNPay transaction API is unavailable", exception);
        }
    }

    private VnpayTransactionResult exchange(Map<String, String> request, boolean query, String expectedTxnRef,
                                            long expectedAmount, String expectedTransactionType) {
        try {
            Map<String, Object> raw = client.post().body(request).retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (raw == null) throw new PaymentProviderException("VNPay returned an empty response");
            Map<String, String> response = new LinkedHashMap<>();
            raw.forEach((key, value) -> response.put(key, value(value)));
            if (!(query ? tmnCode.equals(response.get("vnp_TmnCode"))
                    : optionalEquals(tmnCode, response.get("vnp_TmnCode")))
                    || !expectedTxnRef.equals(response.get("vnp_TxnRef"))
                    || !optionalEquals(request.get("vnp_Command"), response.get("vnp_Command"))
                    || !verifyResponse(response, query)) {
                throw new PaymentProviderException("Invalid VNPay transaction response signature");
            }
            if ("00".equals(response.get("vnp_ResponseCode"))
                    && (!Long.toString(Math.multiplyExact(expectedAmount, 100L)).equals(response.get("vnp_Amount"))
                    || expectedTransactionType != null
                    && !expectedTransactionType.equals(response.get("vnp_TransactionType")))) {
                throw new PaymentProviderException("VNPay transaction response does not match the request");
            }
            return new VnpayTransactionResult(response.get("vnp_ResponseId"), response.get("vnp_ResponseCode"),
                    response.get("vnp_Message"), response.get("vnp_TransactionStatus"),
                    response.get("vnp_TransactionNo"), response.get("vnp_TransactionType"));
        } catch (PaymentProviderException exception) {
            throw exception;
        } catch (HttpClientErrorException exception) {
            throw new PaymentProviderRejectedException("VNPay rejected the transaction request", exception);
        } catch (Exception exception) {
            throw new PaymentProviderException("VNPay transaction API is unavailable", exception);
        }
    }

    private boolean verifyResponse(Map<String, String> response, boolean query) {
        var fields = new java.util.ArrayList<>(List.of("vnp_ResponseId", "vnp_Command", "vnp_ResponseCode",
                "vnp_Message", "vnp_TmnCode", "vnp_TxnRef", "vnp_Amount", "vnp_BankCode", "vnp_PayDate",
                "vnp_TransactionNo", "vnp_TransactionType", "vnp_TransactionStatus", "vnp_OrderInfo"));
        if (query) fields.addAll(List.of("vnp_PromotionCode", "vnp_PromotionAmount"));
        String expected = sign(fields, response);
        String supplied = response.get("vnp_SecureHash");
        return supplied != null && java.security.MessageDigest.isEqual(
                expected.getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                supplied.toLowerCase(java.util.Locale.ROOT).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }

    private Map<String, String> base(String requestId, String command) {
        Map<String, String> request = new LinkedHashMap<>();
        request.put("vnp_RequestId", requestId);
        request.put("vnp_Version", "2.1.0");
        request.put("vnp_Command", command);
        request.put("vnp_TmnCode", tmnCode);
        return request;
    }

    private String sign(List<String> fields, Map<String, String> values) {
        String data = fields.stream().map(field -> value(values.get(field)))
                .collect(java.util.stream.Collectors.joining("|"));
        return VnpaySigner.hmacSha512(hashSecret, data);
    }

    private static String time(Instant instant) { return VNPAY_TIME.format(instant); }
    private static String value(Object value) { return value == null ? "" : value.toString(); }

    private static boolean optionalEquals(String expected, String actual) {
        return actual == null || actual.isBlank() || expected.equals(actual);
    }

    private static String providerActor(String actor) {
        String normalized = actor.replaceAll("[^A-Za-z0-9]", "");
        if (normalized.isEmpty()) normalized = "system";
        return normalized.substring(0, Math.min(normalized.length(), 245));
    }
}
