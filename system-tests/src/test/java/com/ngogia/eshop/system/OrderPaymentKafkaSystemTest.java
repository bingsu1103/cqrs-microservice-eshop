package com.ngogia.eshop.system;

import com.ngogia.eshop.inventory.InventoryServiceApplication;
import com.ngogia.eshop.inventory.domain.ReservationStatus;
import com.ngogia.eshop.inventory.repository.StockReservationRepository;
import com.ngogia.eshop.inventory.service.InventoryService;
import com.ngogia.eshop.inventory.service.RequestMetadata;
import com.ngogia.eshop.order.OrderServiceApplication;
import com.ngogia.eshop.order.command.command.PlaceOrderCommand;
import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import com.ngogia.eshop.order.query.data.OrderViewRepository;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import com.ngogia.eshop.payment.PaymentServiceApplication;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.gateway.BraintreeClient;
import com.ngogia.eshop.payment.gateway.BraintreeRefundResult;
import com.ngogia.eshop.payment.gateway.BraintreeSaleResult;
import com.ngogia.eshop.payment.gateway.BraintreeTransactionResult;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import com.ngogia.eshop.payment.service.BraintreeCheckoutService;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
class OrderPaymentKafkaSystemTest {
    @Container
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka-native:3.8.0");
    @Container
    static final PostgreSQLContainer INVENTORY_DB = postgres("inventory");
    @Container
    static final PostgreSQLContainer ORDER_DB = postgres("orders");
    @Container
    static final PostgreSQLContainer PAYMENT_DB = postgres("payment");
    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

    static ConfigurableApplicationContext inventory;
    static ConfigurableApplicationContext order;
    static ConfigurableApplicationContext payment;

    @BeforeAll
    static void startServices() {
        inventory = application(InventoryServiceApplication.class, "inventory-service/src/main/resources/application.yml",
                database(INVENTORY_DB), Map.of(
                        "spring.flyway.locations", migrations("inventory-service"),
                        "spring.jpa.hibernate.ddl-auto", "update",
                        "eshop.inventory.command-consumer-enabled", "true",
                        "eshop.outbox.relay.enabled", "true",
                        "eshop.outbox.relay.fixed-delay", "100"));
        payment = application(new Class<?>[]{PaymentServiceApplication.class, SandboxBraintreeStub.class},
                "payment-service/src/main/resources/application.yml", database(PAYMENT_DB), Map.of(
                        "spring.flyway.locations", migrations("payment-service"),
                        "spring.jpa.hibernate.ddl-auto", "update",
                        "eshop.payment.command-consumer-enabled", "true",
                        "eshop.payment.outbox-relay-enabled", "true",
                        "eshop.payment.outbox-fixed-delay", "100",
                        "eshop.braintree.merchant-id", "system-test",
                        "eshop.braintree.public-key", "system-test",
                        "eshop.braintree.private-key", "system-test"));
        order = application(OrderServiceApplication.class, "order-service/src/main/resources/application.yml",
                database(ORDER_DB), Map.of(
                        "spring.flyway.locations", migrations("order-service"),
                        "spring.mongodb.uri", MONGO.getConnectionString() + "/order_system_test",
                        "eshop.workflow.relay.enabled", "true",
                        "eshop.workflow.relay.fixed-delay", "100",
                        "eshop.integration.consumer.enabled", "true",
                        "eshop.notification.relay.enabled", "false"));
    }

    @AfterAll
    static void stopServices() {
        close(order);
        close(payment);
        close(inventory);
    }

    @Test
    void completesKafkaHappyPathAndCompensatesInsufficientStock() throws Exception {
        UUID skuId = UUID.randomUUID();
        inventory.getBean(InventoryService.class).adjust(skuId, 5, "system-test seed", "seed-" + skuId,
                new RequestMetadata("system-test", UUID.randomUUID()));

        UUID paidOrderId = placeOrder(skuId, 2);
        PaymentRepository payments = payment.getBean(PaymentRepository.class);
        await(() -> payments.findByOrderId(paidOrderId).isPresent());
        var pending = payments.findByOrderId(paidOrderId).orElseThrow();
        assertThat(pending.getStatus()).isEqualTo(PaymentStatus.PENDING);

        payment.getBean(BraintreeCheckoutService.class).checkout(pending.getProviderTxnRef(), "sandbox-test-nonce");

        OrderViewRepository views = order.getBean(OrderViewRepository.class);
        StockReservationRepository reservations = inventory.getBean(StockReservationRepository.class);
        await(() -> views.findById(paidOrderId).map(view -> view.status() == OrderStatus.CONFIRMED).orElse(false));
        await(() -> !reservations.findAllByOrderId(paidOrderId).isEmpty()
                && reservations.findAllByOrderId(paidOrderId).stream()
                .allMatch(item -> item.getStatus() == ReservationStatus.CONFIRMED));
        assertThat(payments.findByOrderId(paidOrderId).orElseThrow().getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);

        UUID rejectedOrderId = placeOrder(UUID.randomUUID(), 1);
        await(() -> views.findById(rejectedOrderId).map(view -> view.status() == OrderStatus.CANCELLED).orElse(false));
        assertThat(payments.findByOrderId(rejectedOrderId)).isEmpty();
        assertThat(reservations.findAllByOrderId(rejectedOrderId)).isEmpty();
    }

    private static UUID placeOrder(UUID skuId, int quantity) {
        UUID orderId = UUID.randomUUID();
        var line = new OrderLineSnapshot(UUID.randomUUID(), skuId, "System Test Product", "SYS-1",
                Map.of(), 100_000, "VND", quantity);
        var address = new ShippingAddress("System Test", "0900000000", "1 Test Street", "", "Ward",
                "District", "Province", "VN");
        order.getBean(CommandGateway.class).sendAndWait(new PlaceOrderCommand(orderId,
                "SYS-" + orderId.toString().substring(0, 8), "system-customer", "system@example.test",
                "checkout-" + orderId, List.of(line), address, 30_000, 0, Instant.now()));
        return orderId;
    }

    private static ConfigurableApplicationContext application(Class<?> source, String config,
                                                               Map<String, Object> database,
                                                               Map<String, Object> specific) {
        return application(new Class<?>[]{source}, config, database, specific);
    }

    private static ConfigurableApplicationContext application(Class<?>[] sources, String config,
                                                               Map<String, Object> database,
                                                               Map<String, Object> specific) {
        var properties = new java.util.HashMap<String, Object>();
        properties.putAll(database);
        properties.putAll(specific);
        Path repository = Path.of(System.getProperty("maven.multiModuleProjectDirectory", ".."));
        properties.put("spring.config.location", repository.resolve(config).toAbsolutePath().normalize().toUri().toString());
        properties.put("spring.kafka.bootstrap-servers", KAFKA.getBootstrapServers());
        properties.put("server.port", "0");
        properties.put("management.tracing.export.otlp.enabled", "false");
        properties.put("management.otlp.metrics.export.enabled", "false");
        String[] arguments = properties.entrySet().stream()
                .map(entry -> "--" + entry.getKey() + "=" + entry.getValue())
                .toArray(String[]::new);
        return new SpringApplicationBuilder(sources).web(WebApplicationType.SERVLET).run(arguments);
    }

    private static Map<String, Object> database(PostgreSQLContainer database) {
        return Map.of("spring.datasource.url", database.getJdbcUrl(),
                "spring.datasource.username", database.getUsername(),
                "spring.datasource.password", database.getPassword());
    }

    private static PostgreSQLContainer postgres(String database) {
        return new PostgreSQLContainer("postgres:17-alpine")
                .withDatabaseName(database).withUsername(database).withPassword(database + "-test");
    }

    private static String migrations(String service) {
        Path repository = Path.of(System.getProperty("maven.multiModuleProjectDirectory", ".."));
        return "filesystem:" + repository.resolve(service).resolve("src/main/resources/db/migration")
                .toAbsolutePath().normalize();
    }

    private static void await(BooleanSupplier condition) throws Exception {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(30));
        while (!condition.getAsBoolean() && Instant.now().isBefore(deadline)) Thread.sleep(100);
        assertThat(condition.getAsBoolean()).isTrue();
    }

    private static void close(ConfigurableApplicationContext context) {
        if (context != null) context.close();
    }

    @Configuration(proxyBeanMethods = false)
    static class SandboxBraintreeStub {
        @Bean
        @Primary
        BraintreeClient systemTestBraintreeClient() {
            return new BraintreeClient() {
                @Override public String generateClientToken() { return "system-test-token"; }
                @Override public BraintreeSaleResult sale(String nonce, BigDecimal amount, String orderId,
                                                           String idempotencyKey) {
                    return new BraintreeSaleResult(true, "sandbox-transaction-" + orderId, "approved");
                }
                @Override public BraintreeRefundResult refund(String transactionId, BigDecimal amount,
                                                               String idempotencyKey) {
                    return new BraintreeRefundResult(true, "sandbox-refund-" + transactionId, "refunded");
                }
                @Override public BraintreeTransactionResult findSale(String orderId, BigDecimal amount) {
                    return new BraintreeTransactionResult(BraintreeTransactionResult.State.SUCCEEDED,
                            "sandbox-transaction-" + orderId, "settled");
                }
            };
        }
    }
}
