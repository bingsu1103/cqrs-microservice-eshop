package com.ngogia.eshop.catalog.command.data;

import com.ngogia.eshop.catalog.command.command.CreateProductCommand;
import com.ngogia.eshop.catalog.command.command.ChangeProductStatusCommand;
import com.ngogia.eshop.catalog.command.command.UpdateProductCommand;
import com.ngogia.eshop.catalog.command.model.ProductSku;
import com.ngogia.eshop.catalog.query.data.ProductViewRepository;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:catalogcommands;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true",
        "spring.data.mongodb.auto-index-creation=false",
        "axon.eventhandling.processors.catalog-product-projection.mode=subscribing",
        "eshop.outbox.relay.enabled=false"
})
class CatalogCommandPersistenceIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-11-04T08:00:00Z");

    @Autowired
    private CommandGateway commandGateway;

    @Autowired
    private CatalogUniqueKeyRepository uniqueKeyRepository;

    @Autowired
    private CatalogOutboxRepository outboxRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private ProductViewRepository productViewRepository;

    @BeforeEach
    void cleanCommandData() {
        outboxRepository.deleteAllInBatch();
        uniqueKeyRepository.deleteAllInBatch();
        jdbcTemplate.update("delete from snapshot_event_entry");
        jdbcTemplate.update("delete from domain_event_entry");
    }

    @Test
    void storesEventUniqueReservationsAndOutboxAtomically() {
        UUID productId = UUID.randomUUID();
        commandGateway.sendAndWait(create(productId, "logitech-mx-master-3s", "MOUSE-MX3S"));

        assertThat(uniqueKeyRepository.findAll())
                .extracting(CatalogUniqueKey::uniqueKey)
                .containsExactlyInAnyOrder("SLUG:logitech-mx-master-3s", "SKU:MOUSE-MX3S");
        assertThat(outboxRepository.findAll())
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.aggregateId()).isEqualTo(productId);
                    assertThat(event.eventType()).isEqualTo("catalog.product.created.v1");
                    assertThat(event.payload()).contains(productId.toString(), "MOUSE-MX3S");
                });
        assertThat(eventCount(productId)).isEqualTo(1);
    }

    @Test
    void duplicateSlugRollsBackEventAndOutbox() {
        UUID firstProduct = UUID.randomUUID();
        UUID rejectedProduct = UUID.randomUUID();
        commandGateway.sendAndWait(create(firstProduct, "shared-slug", "SKU-FIRST"));

        assertThatThrownBy(() -> commandGateway.sendAndWait(
                create(rejectedProduct, "shared-slug", "SKU-SECOND")
        )).hasMessageContaining("SLUG already exists");

        assertThat(eventCount(rejectedProduct)).isZero();
        assertThat(outboxRepository.count()).isEqualTo(1);
        assertThat(uniqueKeyRepository.findById("SKU:SKU-SECOND")).isEmpty();
    }

    @Test
    void updateReplacesSkuReservationAndWritesAnotherOutboxEvent() {
        UUID productId = UUID.randomUUID();
        commandGateway.sendAndWait(create(productId, "keyboard-keychron-k2", "KEYBOARD-K2"));

        commandGateway.sendAndWait(new UpdateProductCommand(
                productId,
                "Keychron K2 Pro",
                "Updated keyboard",
                UUID.randomUUID(),
                UUID.randomUUID(),
                Map.of("layout", "75%"),
                List.of(sku("KEYBOARD-K2-PRO")),
                NOW.plusSeconds(60)
        ));
        commandGateway.sendAndWait(new ChangeProductStatusCommand(
                productId, ProductStatus.ACTIVE, NOW.plusSeconds(120)
        ));

        assertThat(uniqueKeyRepository.findById("SKU:KEYBOARD-K2")).isEmpty();
        assertThat(uniqueKeyRepository.findById("SKU:KEYBOARD-K2-PRO")).isPresent();
        assertThat(uniqueKeyRepository.findById("SLUG:keyboard-keychron-k2")).isPresent();
        assertThat(outboxRepository.findAll())
                .extracting(CatalogOutboxEvent::eventType)
                .containsExactlyInAnyOrder(
                        "catalog.product.created.v1",
                        "catalog.product.updated.v1",
                        "catalog.product.status-changed.v1"
                );
        assertThat(eventCount(productId)).isEqualTo(3);
    }

    private long eventCount(UUID productId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from domain_event_entry where aggregate_identifier = ?",
                Long.class,
                productId.toString()
        );
        return count == null ? 0 : count;
    }

    private static CreateProductCommand create(UUID productId, String slug, String skuCode) {
        return new CreateProductCommand(
                productId,
                "Product " + skuCode,
                slug,
                "Technology product",
                UUID.randomUUID(),
                UUID.randomUUID(),
                Map.of("color", "black"),
                List.of(sku(skuCode)),
                NOW
        );
    }

    private static ProductSku sku(String code) {
        return new ProductSku(UUID.randomUUID(), code, Map.of("color", "black"), 1_500_000, "VND");
    }
}
