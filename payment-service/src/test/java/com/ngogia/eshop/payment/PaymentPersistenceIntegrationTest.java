package com.ngogia.eshop.payment;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.Refund;
import com.ngogia.eshop.payment.domain.RefundStatus;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import com.ngogia.eshop.payment.repository.RefundRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:payment;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "eshop.payment.provider=VNPAY",
        "eshop.vnpay.tmn-code=TESTCODE",
        "eshop.vnpay.hash-secret=test-secret"
})
@Transactional
class PaymentPersistenceIntegrationTest {
    @Autowired
    PaymentRepository payments;
    @Autowired
    RefundRepository refunds;

    @Test
    void flywaySchemaAndJpaMappingPersistPayment() {
        UUID orderId = UUID.randomUUID();
        Payment payment = new Payment(UUID.randomUUID(), orderId, 50_000, "VND", UUID.randomUUID(),
                "txn-ref", "https://sandbox.vnpayment.vn/pay", Instant.parse("2026-11-10T07:00:00Z"));

        payments.saveAndFlush(payment);

        assertThat(payments.findByOrderId(orderId)).get().extracting(Payment::getProviderTxnRef)
                .isEqualTo("txn-ref");

        payment.succeed("provider-payment-1", Instant.parse("2026-11-10T07:01:00Z"));
        Refund refund = new Refund(UUID.randomUUID(), payment.getId(), 10_000, "refund-key", "03",
                "customer request", "operator", Instant.parse("2026-11-10T07:02:00Z"));
        refunds.saveAndFlush(refund);

        assertThat(refunds.findByIdempotencyKey("refund-key")).get().extracting(Refund::getStatus)
                .isEqualTo(RefundStatus.PENDING);
    }
}
