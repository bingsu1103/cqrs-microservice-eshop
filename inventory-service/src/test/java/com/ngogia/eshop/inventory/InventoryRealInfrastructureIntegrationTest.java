package com.ngogia.eshop.inventory;

import com.ngogia.eshop.inventory.domain.InsufficientStock;
import com.ngogia.eshop.inventory.dto.ReservationResponse;
import com.ngogia.eshop.inventory.repository.InventoryItemRepository;
import com.ngogia.eshop.inventory.repository.InventoryOutboxRepository;
import com.ngogia.eshop.inventory.repository.StockLedgerRepository;
import com.ngogia.eshop.inventory.repository.StockReservationRepository;
import com.ngogia.eshop.inventory.service.IdempotencyConflict;
import com.ngogia.eshop.inventory.service.InventoryService;
import com.ngogia.eshop.inventory.service.RequestMetadata;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(properties = {
        "spring.task.scheduling.enabled=false",
        "eshop.outbox.relay.enabled=false"
})
class InventoryRealInfrastructureIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("inventory")
            .withUsername("inventory")
            .withPassword("inventory-test-only");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired InventoryService inventoryService;
    @Autowired InventoryItemRepository inventoryItems;
    @Autowired StockReservationRepository reservations;
    @Autowired StockLedgerRepository ledger;
    @Autowired InventoryOutboxRepository outbox;

    @BeforeEach
    void cleanDatabase() {
        outbox.deleteAll();
        ledger.deleteAll();
        reservations.deleteAll();
        inventoryItems.deleteAll();
    }

    @Test
    void adjustmentIsAcidAndIdempotentAcrossPostgresTransactions() {
        UUID skuId = UUID.randomUUID();
        RequestMetadata metadata = metadata();
        var first = inventoryService.adjust(skuId, 10, "initial stock", "adjust-1", metadata);
        var replay = inventoryService.adjust(skuId, 10, "initial stock", "adjust-1", metadata());

        assertThat(replay.ledgerId()).isEqualTo(first.ledgerId());
        assertThat(inventoryItems.findById(skuId).orElseThrow().getOnHand()).isEqualTo(10);
        assertThat(ledger.count()).isEqualTo(1);
        assertThat(outbox.count()).isEqualTo(1);
        assertThatThrownBy(() -> inventoryService.adjust(
                skuId, 11, "initial stock", "adjust-1", metadata()))
                .isInstanceOf(IdempotencyConflict.class);
    }

    @Test
    void concurrentReservationsNeverOversell() throws Exception {
        UUID skuId = UUID.randomUUID();
        inventoryService.adjust(skuId, 10, "initial stock", "adjust-concurrent", metadata());

        int success = concurrent(20, index -> {
            try {
                inventoryService.reserve(UUID.randomUUID(), skuId, 1, metadata());
                return true;
            } catch (InsufficientStock expected) {
                return false;
            }
        }).stream().mapToInt(value -> value ? 1 : 0).sum();

        var item = inventoryService.availability(skuId);
        assertThat(success).isEqualTo(10);
        assertThat(item.onHand()).isEqualTo(10);
        assertThat(item.reserved()).isEqualTo(10);
        assertThat(item.available()).isZero();
        assertThat(reservations.count()).isEqualTo(10);
    }

    @Test
    void concurrentDuplicateReserveCreatesOneReservationAndOneStockChange() throws Exception {
        UUID skuId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        inventoryService.adjust(skuId, 10, "initial stock", "adjust-duplicate", metadata());

        List<ReservationResponse> responses = concurrent(12,
                index -> inventoryService.reserve(orderId, skuId, 2, metadata()));
        Set<UUID> reservationIds = responses.stream()
                .map(ReservationResponse::reservationId).collect(Collectors.toSet());

        assertThat(reservationIds).hasSize(1);
        assertThat(reservations.count()).isEqualTo(1);
        assertThat(inventoryService.availability(skuId).reserved()).isEqualTo(2);
        assertThat(ledger.count()).isEqualTo(2); // one adjustment + one reservation
    }

    @Test
    void releaseAndConfirmAreIdempotentAndWriteImmutableHistory() {
        UUID skuId = UUID.randomUUID();
        inventoryService.adjust(skuId, 10, "initial", "adjust-lifecycle", metadata());

        UUID releasedOrder = UUID.randomUUID();
        inventoryService.reserve(releasedOrder, skuId, 2, metadata());
        var released = inventoryService.release(releasedOrder, skuId, "cancelled", metadata());
        var releaseReplay = inventoryService.release(releasedOrder, skuId, "different replay", metadata());
        assertThat(releaseReplay.status()).isEqualTo(released.status());

        UUID confirmedOrder = UUID.randomUUID();
        inventoryService.reserve(confirmedOrder, skuId, 3, metadata());
        var confirmed = inventoryService.confirm(confirmedOrder, skuId, metadata());
        var confirmReplay = inventoryService.confirm(confirmedOrder, skuId, metadata());
        assertThat(confirmReplay.status()).isEqualTo(confirmed.status());

        var item = inventoryService.availability(skuId);
        assertThat(item.onHand()).isEqualTo(7);
        assertThat(item.reserved()).isZero();
        assertThat(ledger.count()).isEqualTo(5);
        assertThat(outbox.count()).isEqualTo(5);
    }

    @Test
    void rejectedBatchCompensatesOnlyReservationsCreatedByThatBatch() {
        UUID stockedSku = UUID.randomUUID();
        UUID emptySku = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        inventoryService.adjust(stockedSku, 5, "initial", "adjust-batch-stocked", metadata());
        inventoryService.adjust(emptySku, 1, "initial", "adjust-batch-empty", metadata());

        var result = inventoryService.reserveAll(orderId, List.of(
                new InventoryService.ReservationLine(stockedSku, 2),
                new InventoryService.ReservationLine(emptySku, 2)), metadata());

        assertThat(result.completed()).isFalse();
        assertThat(result.rejectionReason()).contains("Insufficient stock");
        assertThat(inventoryService.availability(stockedSku).reserved()).isZero();
        assertThat(reservations.findByOrderIdAndSkuId(orderId, stockedSku)).get()
                .extracting(reservation -> reservation.getStatus().name()).isEqualTo("RELEASED");
    }

    private RequestMetadata metadata() {
        return new RequestMetadata("integration-test", UUID.randomUUID());
    }

    private <T> List<T> concurrent(int count, ConcurrentOperation<T> operation) throws Exception {
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(count)) {
            List<Future<T>> futures = new ArrayList<>();
            for (int index = 0; index < count; index++) {
                int taskIndex = index;
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await(10, TimeUnit.SECONDS);
                    return operation.run(taskIndex);
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) results.add(future.get(20, TimeUnit.SECONDS));
            return results;
        }
    }

    @FunctionalInterface
    interface ConcurrentOperation<T> {
        T run(int index);
    }
}
