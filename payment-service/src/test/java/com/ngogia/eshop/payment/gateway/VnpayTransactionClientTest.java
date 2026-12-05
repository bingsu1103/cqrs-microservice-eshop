package com.ngogia.eshop.payment.gateway;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.Refund;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class VnpayTransactionClientTest {
    private static final String SECRET = "secret";
    private static final Instant CREATED = Instant.parse("2026-11-10T07:00:00Z");
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final VnpayTransactionClient client = new VnpayTransactionClient(
            builder.baseUrl("http://vnpay/api").build(), "TESTCODE", SECRET, "127.0.0.1",
            CircuitBreakerRegistry.ofDefaults());

    @Test
    void signsQueryAndVerifiesProviderResponse() throws Exception {
        Map<String, String> response = response("querydr", "00", "00", "01", true);
        server.expect(requestTo("http://vnpay/api")).andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("querydr")))
                .andRespond(withSuccess(new ObjectMapper().writeValueAsString(response), MediaType.APPLICATION_JSON));

        var result = client.query(payment(), "request0000000000000000000000001", CREATED.plusSeconds(60));

        assertThat(result.accepted()).isTrue();
        assertThat(result.transactionStatus()).isEqualTo("00");
        server.verify();
    }

    @Test
    void signsRefundAndRejectsTamperedResponse() throws Exception {
        Payment payment = payment();
        Refund refund = new Refund(UUID.randomUUID(), payment.getId(), 50_000, "key", "02",
                "Hoan tien don hang", "admin-user", CREATED);
        Map<String, String> response = response("refund", "00", "05", "02", false);
        server.expect(requestTo("http://vnpay/api")).andExpect(content().string(containsString("refund")))
                .andExpect(content().string(containsString("adminuser")))
                .andRespond(withSuccess(new ObjectMapper().writeValueAsString(response), MediaType.APPLICATION_JSON));
        assertThat(client.refund(payment, refund, CREATED.plusSeconds(60)).transactionStatus()).isEqualTo("05");
        server.verify();
        server.reset();

        Map<String, String> tampered = response("refund", "00", "00", "02", false);
        tampered.put("vnp_Amount", "1");
        server.expect(requestTo("http://vnpay/api"))
                .andRespond(withSuccess(new ObjectMapper().writeValueAsString(tampered), MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.refund(payment, refund, CREATED.plusSeconds(120)))
                .isInstanceOf(PaymentProviderException.class).hasMessageContaining("signature");
        server.verify();
    }

    @Test
    void rejectsSignedRefundResponseThatDoesNotMatchRequestType() throws Exception {
        Payment payment = payment();
        Refund refund = new Refund(UUID.randomUUID(), payment.getId(), 50_000, "key", "02",
                "Hoan tien don hang", "admin", CREATED);
        Map<String, String> response = response("refund", "00", "00", "03", false);
        server.expect(requestTo("http://vnpay/api"))
                .andRespond(withSuccess(new ObjectMapper().writeValueAsString(response), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.refund(payment, refund, CREATED.plusSeconds(60)))
                .isInstanceOf(PaymentProviderException.class).hasMessageContaining("does not match");
        server.verify();
    }

    @Test
    void openCircuitStopsProviderCallsWithoutRetry() {
        RestClient.Builder localBuilder = RestClient.builder();
        MockRestServiceServer localServer = MockRestServiceServer.bindTo(localBuilder).build();
        localServer.expect(ExpectedCount.twice(), requestTo("http://vnpay/api"))
                .andRespond(withServerError());
        CircuitBreakerRegistry registry = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50)
                .recordException(error -> error instanceof PaymentProviderException)
                .build());
        VnpayTransactionClient protectedClient = new VnpayTransactionClient(
                localBuilder.baseUrl("http://vnpay/api").build(), "TESTCODE", SECRET, "127.0.0.1", registry);

        assertThatThrownBy(() -> protectedClient.query(payment(), "request0000000000000000000000001", CREATED))
                .isInstanceOf(PaymentProviderException.class);
        assertThatThrownBy(() -> protectedClient.query(payment(), "request0000000000000000000000002", CREATED))
                .isInstanceOf(PaymentProviderException.class);
        assertThatThrownBy(() -> protectedClient.query(payment(), "request0000000000000000000000003", CREATED))
                .isInstanceOf(PaymentProviderException.class);
        localServer.verify();
    }

    @Test
    void providerClientRejectionDoesNotOpenSharedCircuit() {
        RestClient.Builder localBuilder = RestClient.builder();
        MockRestServiceServer localServer = MockRestServiceServer.bindTo(localBuilder).build();
        localServer.expect(ExpectedCount.times(3), requestTo("http://vnpay/api"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        CircuitBreakerRegistry registry = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50)
                .ignoreException(error -> error instanceof PaymentProviderRejectedException)
                .build());
        VnpayTransactionClient protectedClient = new VnpayTransactionClient(
                localBuilder.baseUrl("http://vnpay/api").build(), "TESTCODE", SECRET, "127.0.0.1", registry);

        for (int attempt = 0; attempt < 3; attempt++) {
            int currentAttempt = attempt;
            assertThatThrownBy(() -> protectedClient.query(payment(),
                    "request000000000000000000000000" + currentAttempt, CREATED))
                    .isInstanceOf(PaymentProviderRejectedException.class);
        }

        assertThat(registry.circuitBreaker("vnpayProvider").getState())
                .isEqualTo(io.github.resilience4j.circuitbreaker.CircuitBreaker.State.CLOSED);
        assertThat(registry.circuitBreaker("vnpayProvider").getMetrics().getNumberOfBufferedCalls())
                .isZero();
        localServer.verify();
    }

    private Payment payment() {
        Payment payment = new Payment(UUID.randomUUID(), UUID.randomUUID(), 50_000, "VND", UUID.randomUUID(),
                "txn-ref", "https://pay", CREATED);
        payment.succeed("123456", CREATED.plusSeconds(30));
        return payment;
    }

    private Map<String, String> response(String command, String responseCode, String status,
                                         String type, boolean query) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("vnp_ResponseId", "response-1");
        values.put("vnp_Command", command);
        values.put("vnp_ResponseCode", responseCode);
        values.put("vnp_Message", "Success");
        values.put("vnp_TmnCode", "TESTCODE");
        values.put("vnp_TxnRef", "txn-ref");
        values.put("vnp_Amount", "5000000");
        values.put("vnp_BankCode", "NCB");
        values.put("vnp_PayDate", "20261110140000");
        values.put("vnp_TransactionNo", "654321");
        values.put("vnp_TransactionType", type);
        values.put("vnp_TransactionStatus", status);
        values.put("vnp_OrderInfo", "Order");
        if (query) {
            values.put("vnp_PromotionCode", "");
            values.put("vnp_PromotionAmount", "");
        }
        List<String> fields = new java.util.ArrayList<>(List.of("vnp_ResponseId", "vnp_Command",
                "vnp_ResponseCode", "vnp_Message", "vnp_TmnCode", "vnp_TxnRef", "vnp_Amount",
                "vnp_BankCode", "vnp_PayDate", "vnp_TransactionNo", "vnp_TransactionType",
                "vnp_TransactionStatus", "vnp_OrderInfo"));
        if (query) fields.addAll(List.of("vnp_PromotionCode", "vnp_PromotionAmount"));
        String signed = fields.stream().map(field -> values.getOrDefault(field, ""))
                .collect(Collectors.joining("|"));
        values.put("vnp_SecureHash", VnpaySigner.hmacSha512(SECRET, signed));
        return values;
    }
}
