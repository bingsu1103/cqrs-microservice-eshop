package com.ngogia.eshop.order;

import com.ngogia.eshop.order.command.command.PlaceOrderCommand;
import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import com.ngogia.eshop.order.query.data.OrderViewRepository;
import com.ngogia.eshop.order.integration.OrderIntegrationInbox;
import com.ngogia.eshop.order.integration.OrderIntegrationInboxRepository;
import com.ngogia.eshop.order.saga.OrderWorkflowOutboxRepository;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties = {
        "spring.data.mongodb.auto-index-creation=true",
        "axon.eventhandling.processors.order-projection.mode=pooled"
})
class OrderRealInfrastructureIntegrationTest {
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine")
            .withDatabaseName("orders").withUsername("orders").withPassword("orders-test");
    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.mongodb.uri", () -> MONGO.getConnectionString() + "/order_read");
    }

    @Autowired CommandGateway commands;
    @Autowired OrderViewRepository views;
    @Autowired OrderWorkflowOutboxRepository workflowOutbox;
    @Autowired OrderIntegrationInboxRepository integrationInbox;
    @Autowired JdbcTemplate jdbc;

    @Test
    void persistsEventSagaStateOutboxAndMongoProjectionWithoutAxonServer() throws Exception {
        UUID orderId = UUID.randomUUID();
        var line = new OrderLineSnapshot(UUID.randomUUID(), UUID.randomUUID(), "Monitor", "MON-1",
                Map.of("size", "27"), 5_000_000, "VND", 1);
        var address = new ShippingAddress("Nguyen A", "0900", "1 Street", "", "Ward",
                "District", "Province", "VN");
        commands.sendAndWait(new PlaceOrderCommand(orderId, "ORD-TEST-" + orderId.toString().substring(0, 8),
                "customer-test", "key-" + orderId, List.of(line), address, 30_000, 0, Instant.now()));

        await(() -> views.findById(orderId).isPresent());
        assertThat(views.findById(orderId)).get().satisfies(view -> {
            assertThat(view.totalAmount()).isEqualTo(5_030_000);
            assertThat(view.customerId()).isEqualTo("customer-test");
        });
        assertThat(workflowOutbox.findAll()).hasSize(1);
        assertThat(jdbc.queryForObject("select count(*) from domain_event_entry where aggregate_identifier = ?",
                Long.class, orderId.toString())).isEqualTo(1L);
        assertThat(jdbc.queryForObject("select count(*) from saga_entry", Long.class)).isEqualTo(1L);
        assertThat(jdbc.queryForObject("select count(*) from order_idempotency_key where order_id = ?",
                Long.class, orderId)).isEqualTo(1L);
        UUID integrationEventId = UUID.randomUUID();
        integrationInbox.saveAndFlush(new OrderIntegrationInbox(
                integrationEventId, "inventory.events", "StockReservationCompleted", Instant.now()));
        assertThat(jdbc.queryForObject("select count(*) from order_integration_inbox where event_id = ?",
                Long.class, integrationEventId)).isEqualTo(1L);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) Thread.sleep(100);
        assertThat(condition.getAsBoolean()).as("Mongo order projection became consistent").isTrue();
    }
}
