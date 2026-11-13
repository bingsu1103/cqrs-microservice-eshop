package com.ngogia.eshop.catalog;

import com.ngogia.eshop.catalog.command.command.ChangeProductStatusCommand;
import com.ngogia.eshop.catalog.command.command.CreateProductCommand;
import com.ngogia.eshop.catalog.command.command.CreateTaxonomyCommand;
import com.ngogia.eshop.catalog.command.command.ChangeTaxonomyStatusCommand;
import com.ngogia.eshop.catalog.command.command.SetProductMediaCommand;
import com.ngogia.eshop.catalog.command.data.CatalogOutboxRelay;
import com.ngogia.eshop.catalog.command.data.CatalogOutboxRepository;
import com.ngogia.eshop.catalog.command.data.OutboxStatus;
import com.ngogia.eshop.catalog.command.model.ProductSku;
import com.ngogia.eshop.catalog.command.model.ProductMedia;
import com.ngogia.eshop.catalog.query.data.ProductViewRepository;
import com.ngogia.eshop.catalog.query.projection.CatalogProjectionRebuildService;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties = {
        "spring.data.mongodb.auto-index-creation=true",
        "eshop.outbox.relay.enabled=true",
        "eshop.outbox.relay.fixed-delay=600000",
        "eshop.outbox.relay.topic=catalog.events.integration-test"
})
class CatalogRealInfrastructureIntegrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("catalog")
            .withUsername("catalog")
            .withPassword("catalog-test");

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

    @Container
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka-native:3.8.0");

    @DynamicPropertySource
    static void infrastructureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.mongodb.uri", () -> MONGO.getConnectionString() + "/catalog_read");
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
    }

    @Autowired
    CommandGateway commandGateway;

    @Autowired
    ProductViewRepository productViews;

    @Autowired
    CatalogOutboxRepository outbox;

    @Autowired
    CatalogOutboxRelay relay;

    @Autowired
    CatalogProjectionRebuildService rebuildService;

    @Test
    void persistsEventsProjectsMongoAndPublishesOutboxToKafka() throws Exception {
        UUID productId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        Instant now = Instant.now();

        commandGateway.sendAndWait(new CreateTaxonomyCommand(
                brandId, TaxonomyType.BRAND, "Logitech", "logitech-" + brandId.toString().substring(0, 8), now
        ));
        commandGateway.sendAndWait(new ChangeTaxonomyStatusCommand(
                brandId, TaxonomyType.BRAND, ProductStatus.ACTIVE, now.plusMillis(1)
        ));
        commandGateway.sendAndWait(new CreateTaxonomyCommand(
                categoryId, TaxonomyType.CATEGORY, "Mouse", "mouse-" + categoryId.toString().substring(0, 8), now
        ));
        commandGateway.sendAndWait(new ChangeTaxonomyStatusCommand(
                categoryId, TaxonomyType.CATEGORY, ProductStatus.ACTIVE, now.plusMillis(1)
        ));

        commandGateway.sendAndWait(new CreateProductCommand(
                productId,
                "Logitech MX Master 3S",
                "logitech-mx-master-3s-" + productId.toString().substring(0, 8),
                "Wireless productivity mouse",
                brandId,
                categoryId,
                Map.of("color", "graphite"),
                List.of(new ProductSku(skuId, "MX3S-" + productId.toString().substring(0, 8),
                        Map.of("color", "graphite"), 2_490_000, "VND")),
                now
        ));
        commandGateway.sendAndWait(new ChangeProductStatusCommand(
                productId, ProductStatus.ACTIVE, now.plusMillis(1)
        ));
        commandGateway.sendAndWait(new SetProductMediaCommand(
                productId,
                List.of(new ProductMedia(
                        "catalog/products/" + productId + "/front.webp", "Mouse front", 0
                )),
                now.plusMillis(2)
        ));

        await(() -> productViews.findById(productId)
                .filter(view -> view.status() == ProductStatus.ACTIVE
                        && view.aggregateVersion() == 2 && view.media().size() == 1)
                .isPresent());
        var rebuild = rebuildService.rebuild();
        assertThat(rebuild.products()).isEqualTo(1);
        assertThat(rebuild.taxonomies()).isEqualTo(2);
        assertThat(rebuild.replayedEvents()).isEqualTo(7);
        assertThat(productViews.findById(productId)).isPresent();
        assertThat(outbox.findAll()).hasSize(7);

        try (KafkaConsumer<String, String> consumer = consumer()) {
            consumer.subscribe(List.of("catalog.events.integration-test"));
            consumer.poll(Duration.ofMillis(100));
            relay.publishPending();

            List<String> payloads = new ArrayList<>();
            long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
            while (payloads.size() < 7 && System.nanoTime() < deadline) {
                consumer.poll(Duration.ofMillis(250)).forEach(record -> payloads.add(record.value()));
            }

            assertThat(payloads).hasSize(7);
            assertThat(payloads).anySatisfy(payload -> assertThat(payload).contains(productId.toString()));
            assertThat(payloads).anySatisfy(payload -> assertThat(payload).contains(brandId.toString()));
            assertThat(payloads).anySatisfy(payload -> assertThat(payload).contains(categoryId.toString()));
        }
        assertThat(outbox.findAll())
                .allSatisfy(event -> assertThat(event.status()).isEqualTo(OutboxStatus.PUBLISHED));
    }

    private KafkaConsumer<String, String> consumer() {
        Properties properties = new Properties();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "catalog-real-infrastructure-" + UUID.randomUUID());
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        return new KafkaConsumer<>(properties);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            Thread.sleep(100);
        }
        assertThat(condition.getAsBoolean()).as("Mongo projection became consistent").isTrue();
    }
}
