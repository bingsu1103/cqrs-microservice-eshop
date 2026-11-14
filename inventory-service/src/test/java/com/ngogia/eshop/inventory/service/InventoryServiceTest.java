package com.ngogia.eshop.inventory.service;

import com.ngogia.eshop.inventory.domain.InventoryItem;
import com.ngogia.eshop.inventory.domain.InventoryRuleViolation;
import com.ngogia.eshop.inventory.domain.LedgerOperation;
import com.ngogia.eshop.inventory.domain.ReservationStatus;
import com.ngogia.eshop.inventory.domain.StockLedgerEntry;
import com.ngogia.eshop.inventory.domain.StockReservation;
import com.ngogia.eshop.inventory.repository.InventoryIdempotencyLock;
import com.ngogia.eshop.inventory.repository.InventoryItemRepository;
import com.ngogia.eshop.inventory.repository.StockLedgerRepository;
import com.ngogia.eshop.inventory.repository.StockReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.List;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-04T12:00:00Z");
    private static final UUID SKU_ID = UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID ORDER_ID = UUID.fromString("00000000-0000-0000-0000-000000000201");
    private static final UUID CORRELATION_ID = UUID.fromString("00000000-0000-0000-0000-000000000301");
    private static final RequestMetadata METADATA = new RequestMetadata("actor-1", CORRELATION_ID);

    @Mock InventoryItemRepository inventoryItems;
    @Mock StockReservationRepository reservations;
    @Mock StockLedgerRepository ledger;
    @Mock InventoryIdempotencyLock idempotencyLock;
    @Mock InventoryOutboxService outbox;

    private InventoryService service;

    @BeforeEach
    void setUp() {
        service = new InventoryService(inventoryItems, reservations, ledger, idempotencyLock, outbox,
                Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofMinutes(15));
    }

    @Test
    void returnsAvailability() {
        InventoryItem item = stocked(10);
        item.reserve(3, NOW);
        when(inventoryItems.findById(SKU_ID)).thenReturn(Optional.of(item));
        var response = service.availability(SKU_ID);
        assertThat(response.onHand()).isEqualTo(10);
        assertThat(response.reserved()).isEqualTo(3);
        assertThat(response.available()).isEqualTo(7);
    }

    @Test
    void listsInventoryWithAdminFiltersAndValidatesPagination() {
        InventoryItem item = stocked(10);
        when(inventoryItems.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 20), 1));

        var response = service.listInventory(SKU_ID, true, 5, 0, 20);

        assertThat(response.content()).singleElement().satisfies(stock ->
                assertThat(stock.skuId()).isEqualTo(SKU_ID));
        assertThat(response.totalElements()).isEqualTo(1);
        assertThatThrownBy(() -> service.listInventory(null, false, -1, 0, 20))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.listInventory(null, false, 10, -1, 20))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void returnsExistingInventoryForCatalogSkuBatchInRequestedOrder() {
        UUID missingSkuId = UUID.fromString("00000000-0000-0000-0000-000000000102");
        InventoryItem item = stocked(10);
        when(inventoryItems.findAllById(List.of(missingSkuId, SKU_ID))).thenReturn(List.of(item));

        var response = service.inventoryBatch(List.of(missingSkuId, SKU_ID, SKU_ID));

        assertThat(response).singleElement().satisfies(stock ->
                assertThat(stock.skuId()).isEqualTo(SKU_ID));
        assertThatThrownBy(() -> service.inventoryBatch(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void listsReservationsWithInventorySnapshot() {
        InventoryItem item = stocked(10);
        StockReservation reservation = reservation(2);
        when(reservations.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(reservation), PageRequest.of(0, 20), 1));
        when(inventoryItems.findAllById(any())).thenReturn(List.of(item));

        var response = service.listReservations(ReservationStatus.ACTIVE, ORDER_ID, SKU_ID,
                NOW.plusSeconds(600), 0, 20);

        assertThat(response.content()).singleElement().satisfies(result -> {
            assertThat(result.reservationId()).isEqualTo(reservation.getId());
            assertThat(result.onHand()).isEqualTo(10);
        });
        assertThat(response.totalPages()).isEqualTo(1);
    }

    @Test
    void returnsLedgerPageAndValidatesSize() {
        StockLedgerEntry entry = new StockLedgerEntry(UUID.randomUUID(), SKU_ID, null,
                LedgerOperation.ADJUST, 10, 0, 10, 0, "initial", "adjust-1",
                "actor", CORRELATION_ID, NOW);
        when(ledger.findBySkuIdOrderByOccurredAtDesc(org.mockito.ArgumentMatchers.eq(SKU_ID), any()))
                .thenReturn(new PageImpl<>(java.util.List.of(entry)));
        assertThat(service.ledger(SKU_ID, 50)).singleElement()
                .satisfies(result -> assertThat(result.operation()).isEqualTo(LedgerOperation.ADJUST));
        assertThatThrownBy(() -> service.ledger(SKU_ID, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.ledger(SKU_ID, 101)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingInventory() {
        when(inventoryItems.findById(SKU_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.availability(SKU_ID)).isInstanceOf(InventoryNotFound.class);
    }

    @Test
    void adjustsStockAndWritesLedgerAndOutbox() {
        InventoryItem item = InventoryItem.empty(SKU_ID, NOW);
        when(ledger.findByIdempotencyKey("adjust-1")).thenReturn(Optional.empty());
        when(inventoryItems.findByIdForUpdate(SKU_ID)).thenReturn(Optional.of(item));

        var response = service.adjust(SKU_ID, 10, " initial stock ", "adjust-1", METADATA);

        assertThat(response.onHand()).isEqualTo(10);
        assertThat(response.available()).isEqualTo(10);
        verify(idempotencyLock).acquire("inventory-adjustment:adjust-1");
        verify(inventoryItems).ensureExists(SKU_ID, NOW);
        verify(ledger).save(any(StockLedgerEntry.class));
        verify(outbox).append(any());
    }

    @Test
    void returnsSameAdjustmentForSameIdempotencyKey() {
        StockLedgerEntry existing = new StockLedgerEntry(UUID.randomUUID(), SKU_ID, null,
                LedgerOperation.ADJUST, 10, 0, 10, 0, "initial stock", "adjust-1",
                "actor", CORRELATION_ID, NOW);
        when(ledger.findByIdempotencyKey("adjust-1")).thenReturn(Optional.of(existing));

        var response = service.adjust(SKU_ID, 10, "initial stock", "adjust-1", METADATA);

        assertThat(response.ledgerId()).isEqualTo(existing.getId());
        verify(inventoryItems, never()).ensureExists(any(), any());
        verify(outbox, never()).append(any());
    }

    @Test
    void rejectsIdempotencyKeyReuseWithDifferentPayloadAndInvalidKeys() {
        StockLedgerEntry existing = new StockLedgerEntry(UUID.randomUUID(), SKU_ID, null,
                LedgerOperation.ADJUST, 10, 0, 10, 0, "initial", "adjust-1",
                "actor", CORRELATION_ID, NOW);
        when(ledger.findByIdempotencyKey("adjust-1")).thenReturn(Optional.of(existing));
        assertThatThrownBy(() -> service.adjust(SKU_ID, 11, "initial", "adjust-1", METADATA))
                .isInstanceOf(IdempotencyConflict.class);
        assertThatThrownBy(() -> service.adjust(SKU_ID, 1, "reason", " ", METADATA))
                .isInstanceOf(IdempotencyConflict.class);
        assertThatThrownBy(() -> service.adjust(SKU_ID, 1, "reason", "x".repeat(129), METADATA))
                .isInstanceOf(IdempotencyConflict.class);
    }

    @Test
    void reservesStockAndReturnsExistingReservationIdempotently() {
        InventoryItem item = stocked(10);
        when(inventoryItems.findByIdForUpdate(SKU_ID)).thenReturn(Optional.of(item));
        when(reservations.findByOrderIdAndSkuId(ORDER_ID, SKU_ID)).thenReturn(Optional.empty());

        var created = service.reserve(ORDER_ID, SKU_ID, 4, METADATA);
        assertThat(created.status()).isEqualTo(ReservationStatus.ACTIVE);
        assertThat(created.reserved()).isEqualTo(4);
        assertThat(created.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        ArgumentCaptor<StockReservation> captor = ArgumentCaptor.forClass(StockReservation.class);
        verify(reservations).save(captor.capture());
        verify(ledger).save(any());
        verify(outbox).append(any());

        when(reservations.findByOrderIdAndSkuId(ORDER_ID, SKU_ID))
                .thenReturn(Optional.of(captor.getValue()));
        var repeated = service.reserve(ORDER_ID, SKU_ID, 4, METADATA);
        assertThat(repeated.reservationId()).isEqualTo(created.reservationId());
    }

    @Test
    void rejectsReserveReplayWithDifferentQuantity() {
        InventoryItem item = stocked(10);
        StockReservation reservation = reservation(2);
        when(inventoryItems.findByIdForUpdate(SKU_ID)).thenReturn(Optional.of(item));
        when(reservations.findByOrderIdAndSkuId(ORDER_ID, SKU_ID)).thenReturn(Optional.of(reservation));
        assertThatThrownBy(() -> service.reserve(ORDER_ID, SKU_ID, 3, METADATA))
                .isInstanceOf(IdempotencyConflict.class);
    }

    @Test
    void reservesBatchAndCompensatesEarlierLinesWhenOneIsRejected() {
        UUID secondSku = UUID.fromString("00000000-0000-0000-0000-000000000102");
        InventoryItem first = stocked(10);
        InventoryItem second = InventoryItem.empty(secondSku, NOW);
        when(inventoryItems.findByIdForUpdate(SKU_ID)).thenReturn(Optional.of(first));
        when(inventoryItems.findByIdForUpdate(secondSku)).thenReturn(Optional.of(second));
        when(reservations.findByOrderIdAndSkuId(ORDER_ID, SKU_ID)).thenReturn(Optional.empty());
        when(reservations.findByOrderIdAndSkuId(ORDER_ID, secondSku)).thenReturn(Optional.empty());
        when(reservations.save(any(StockReservation.class))).thenAnswer(invocation -> {
            StockReservation saved = invocation.getArgument(0);
            if (saved.getSkuId().equals(SKU_ID)) {
                when(reservations.findByOrderIdAndSkuId(ORDER_ID, SKU_ID)).thenReturn(Optional.of(saved));
            }
            return saved;
        });

        var result = service.reserveAll(ORDER_ID, List.of(
                new InventoryService.ReservationLine(SKU_ID, 2),
                new InventoryService.ReservationLine(secondSku, 1)), METADATA);

        assertThat(result.completed()).isFalse();
        assertThat(result.rejectionReason()).contains("Insufficient stock");
        assertThat(first.getReserved()).isZero();
        ArgumentCaptor<StockLedgerEntry> entries = ArgumentCaptor.forClass(StockLedgerEntry.class);
        verify(ledger, org.mockito.Mockito.times(2)).save(entries.capture());
        assertThat(entries.getAllValues()).extracting(StockLedgerEntry::getOperation)
                .containsExactly(LedgerOperation.RESERVE, LedgerOperation.RELEASE);
    }

    @Test
    void releasesAndConfirmsReservationsIdempotently() {
        InventoryItem releaseItem = stocked(10);
        releaseItem.reserve(2, NOW);
        StockReservation released = reservation(2);
        when(inventoryItems.findByIdForUpdate(SKU_ID)).thenReturn(Optional.of(releaseItem));
        when(reservations.findByOrderIdAndSkuId(ORDER_ID, SKU_ID)).thenReturn(Optional.of(released));
        var releaseResponse = service.release(ORDER_ID, SKU_ID, null, METADATA);
        assertThat(releaseResponse.status()).isEqualTo(ReservationStatus.RELEASED);
        assertThat(releaseResponse.reserved()).isZero();
        service.release(ORDER_ID, SKU_ID, "ignored replay", METADATA);

        InventoryItem confirmItem = stocked(10);
        confirmItem.reserve(2, NOW);
        StockReservation confirmed = reservation(2);
        when(inventoryItems.findByIdForUpdate(SKU_ID)).thenReturn(Optional.of(confirmItem));
        when(reservations.findByOrderIdAndSkuId(ORDER_ID, SKU_ID)).thenReturn(Optional.of(confirmed));
        var confirmResponse = service.confirm(ORDER_ID, SKU_ID, METADATA);
        assertThat(confirmResponse.status()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(confirmResponse.onHand()).isEqualTo(8);
        assertThat(confirmResponse.reserved()).isZero();
        service.confirm(ORDER_ID, SKU_ID, METADATA);
    }

    @Test
    void returnsReservationAndRejectsMissingReservation() {
        InventoryItem item = stocked(5);
        StockReservation reservation = reservation(2);
        when(reservations.findByOrderIdAndSkuId(ORDER_ID, SKU_ID)).thenReturn(Optional.of(reservation));
        when(inventoryItems.findById(SKU_ID)).thenReturn(Optional.of(item));
        assertThat(service.getReservation(ORDER_ID, SKU_ID).quantity()).isEqualTo(2);

        when(reservations.findByOrderIdAndSkuId(ORDER_ID, SKU_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getReservation(ORDER_ID, SKU_ID))
                .isInstanceOf(ReservationNotFound.class);
    }

    private InventoryItem stocked(long quantity) {
        InventoryItem item = InventoryItem.empty(SKU_ID, NOW);
        item.adjust(quantity, NOW);
        return item;
    }

    private StockReservation reservation(long quantity) {
        return new StockReservation(UUID.randomUUID(), ORDER_ID, SKU_ID, quantity,
                NOW.plus(Duration.ofMinutes(15)), NOW);
    }
}
