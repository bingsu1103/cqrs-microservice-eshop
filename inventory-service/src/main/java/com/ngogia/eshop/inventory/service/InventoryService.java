package com.ngogia.eshop.inventory.service;

import com.ngogia.eshop.inventory.domain.InventoryItem;
import com.ngogia.eshop.inventory.domain.InventoryRuleViolation;
import com.ngogia.eshop.inventory.domain.LedgerOperation;
import com.ngogia.eshop.inventory.domain.ReservationStatus;
import com.ngogia.eshop.inventory.domain.StockLedgerEntry;
import com.ngogia.eshop.inventory.domain.StockReservation;
import com.ngogia.eshop.inventory.dto.InventoryResponse;
import com.ngogia.eshop.inventory.dto.InventoryPageResponse;
import com.ngogia.eshop.inventory.dto.ReservationPageResponse;
import com.ngogia.eshop.inventory.dto.ReservationResponse;
import com.ngogia.eshop.inventory.dto.StockAdjustmentResponse;
import com.ngogia.eshop.inventory.dto.StockLedgerResponse;
import com.ngogia.eshop.inventory.event.InventoryIntegrationEventV1;
import com.ngogia.eshop.inventory.repository.InventoryIdempotencyLock;
import com.ngogia.eshop.inventory.repository.InventoryItemRepository;
import com.ngogia.eshop.inventory.repository.StockLedgerRepository;
import com.ngogia.eshop.inventory.repository.StockReservationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.List;

@Service
public class InventoryService {

    private final InventoryItemRepository inventoryItems;
    private final StockReservationRepository reservations;
    private final StockLedgerRepository ledger;
    private final InventoryIdempotencyLock idempotencyLock;
    private final InventoryOutboxService outbox;
    private final Clock clock;
    private final Duration reservationTtl;

    public InventoryService(InventoryItemRepository inventoryItems,
                            StockReservationRepository reservations,
                            StockLedgerRepository ledger,
                            InventoryIdempotencyLock idempotencyLock,
                            InventoryOutboxService outbox,
                            Clock clock,
                            @Value("${eshop.inventory.reservation-ttl}") Duration reservationTtl) {
        this.inventoryItems = inventoryItems;
        this.reservations = reservations;
        this.ledger = ledger;
        this.idempotencyLock = idempotencyLock;
        this.outbox = outbox;
        this.clock = clock;
        this.reservationTtl = reservationTtl;
    }

    @Transactional(readOnly = true)
    public InventoryResponse availability(UUID skuId) {
        return inventoryItems.findById(skuId).map(this::inventoryResponse)
                .orElseThrow(() -> new InventoryNotFound(skuId));
    }

    @Transactional(readOnly = true)
    public InventoryPageResponse listInventory(UUID skuId, boolean lowStock, long threshold, int page, int size) {
        validatePage(page, size);
        if (threshold < 0) throw new IllegalArgumentException("Low-stock threshold must not be negative");
        Specification<InventoryItem> filter = (root, query, builder) -> builder.conjunction();
        if (skuId != null) filter = filter.and((root, query, builder) -> builder.equal(root.get("skuId"), skuId));
        if (lowStock) filter = filter.and((root, query, builder) -> builder.lessThanOrEqualTo(
                builder.diff(root.get("onHand"), root.get("reserved")), threshold));
        var result = inventoryItems.findAll(filter,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt")));
        return new InventoryPageResponse(result.stream().map(this::inventoryResponse).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> inventoryBatch(List<UUID> skuIds) {
        if (skuIds == null || skuIds.isEmpty()) {
            throw new IllegalArgumentException("SKU IDs must not be empty");
        }
        List<UUID> distinctSkuIds = skuIds.stream().distinct().toList();
        if (distinctSkuIds.size() > 200) {
            throw new IllegalArgumentException("A maximum of 200 SKU IDs is allowed");
        }
        Map<UUID, InventoryItem> bySkuId = inventoryItems.findAllById(distinctSkuIds).stream()
                .collect(java.util.stream.Collectors.toMap(InventoryItem::getSkuId, item -> item));
        return distinctSkuIds.stream()
                .map(bySkuId::get)
                .filter(java.util.Objects::nonNull)
                .map(this::inventoryResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReservationPageResponse listReservations(ReservationStatus status, UUID orderId, UUID skuId,
                                                    Instant expiresBefore, int page, int size) {
        validatePage(page, size);
        Specification<StockReservation> filter = (root, query, builder) -> builder.conjunction();
        if (status != null) filter = filter.and((root, query, builder) -> builder.equal(root.get("status"), status));
        if (orderId != null) filter = filter.and((root, query, builder) -> builder.equal(root.get("orderId"), orderId));
        if (skuId != null) filter = filter.and((root, query, builder) -> builder.equal(root.get("skuId"), skuId));
        if (expiresBefore != null) filter = filter.and((root, query, builder) ->
                builder.lessThanOrEqualTo(root.get("expiresAt"), expiresBefore));
        var result = reservations.findAll(filter,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt")));
        Map<UUID, InventoryItem> items = inventoryItems.findAllById(
                        result.stream().map(StockReservation::getSkuId).distinct().toList()).stream()
                .collect(java.util.stream.Collectors.toMap(InventoryItem::getSkuId, item -> item));
        List<ReservationResponse> content = result.stream().map(reservation -> {
            InventoryItem item = items.get(reservation.getSkuId());
            if (item == null) throw new InventoryNotFound(reservation.getSkuId());
            return reservationResponse(reservation, item);
        }).toList();
        return new ReservationPageResponse(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public List<StockLedgerResponse> ledger(UUID skuId, int size) {
        if (size < 1 || size > 100) throw new IllegalArgumentException("Ledger size must be between 1 and 100");
        return ledger.findBySkuIdOrderByOccurredAtDesc(skuId, PageRequest.of(0, size)).stream()
                .map(this::ledgerResponse)
                .toList();
    }

    @Transactional
    public StockAdjustmentResponse adjust(UUID skuId, long delta, String reason,
                                          String idempotencyKey, RequestMetadata metadata) {
        validateIdempotencyKey(idempotencyKey);
        idempotencyLock.acquire("inventory-adjustment:" + idempotencyKey);
        var existing = ledger.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) return repeatedAdjustment(existing.get(), skuId, delta, reason);

        Instant now = clock.instant();
        inventoryItems.ensureExists(skuId, now);
        InventoryItem item = inventoryItems.findByIdForUpdate(skuId)
                .orElseThrow(() -> new InventoryNotFound(skuId));
        item.adjust(delta, now);
        StockLedgerEntry entry = new StockLedgerEntry(
                UUID.randomUUID(), skuId, null, LedgerOperation.ADJUST,
                delta, 0, item.getOnHand(), item.getReserved(), reason.strip(),
                idempotencyKey, metadata.actorId(), metadata.correlationId(), now);
        ledger.save(entry);
        appendEvent("StockAdjusted", skuId, metadata.correlationId(), now, Map.of(
                "skuId", skuId, "delta", delta, "onHand", item.getOnHand(),
                "reserved", item.getReserved(), "reason", reason.strip()));
        return adjustmentResponse(entry);
    }

    @Transactional
    public ReservationResponse reserve(UUID orderId, UUID skuId, long quantity, RequestMetadata metadata) {
        Instant now = clock.instant();
        InventoryItem item = lockedItem(skuId);
        var existing = reservations.findByOrderIdAndSkuId(orderId, skuId);
        if (existing.isPresent()) {
            if (!existing.get().matches(quantity)) {
                throw new IdempotencyConflict("Reservation already exists with a different quantity");
            }
            return reservationResponse(existing.get(), item);
        }
        item.reserve(quantity, now);
        StockReservation reservation = new StockReservation(
                UUID.randomUUID(), orderId, skuId, quantity, now.plus(reservationTtl), now);
        reservations.save(reservation);
        saveReservationLedger(item, reservation, LedgerOperation.RESERVE, 0, quantity,
                "order-reservation", metadata, now);
        appendReservationEvent("StockReserved", reservation, item, metadata.correlationId(), now);
        return reservationResponse(reservation, item);
    }

    @Transactional
    public BatchReservationResult reserveAll(UUID orderId, List<ReservationLine> lines,
                                             RequestMetadata metadata) {
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("Reservation lines must not be empty");
        }
        List<UUID> created = new ArrayList<>();
        try {
            for (ReservationLine line : lines) {
                boolean alreadyExists = reservations.findByOrderIdAndSkuId(orderId, line.skuId()).isPresent();
                reserve(orderId, line.skuId(), line.quantity(), metadata);
                if (!alreadyExists) created.add(line.skuId());
            }
            return BatchReservationResult.completed(lines.size());
        } catch (InventoryRuleViolation | InventoryNotFound | IdempotencyConflict exception) {
            for (int index = created.size() - 1; index >= 0; index--) {
                release(orderId, created.get(index), "batch-reservation-compensation", metadata);
            }
            return BatchReservationResult.rejected(exception.getMessage());
        }
    }

    @Transactional
    public ReservationResponse release(UUID orderId, UUID skuId, String reason, RequestMetadata metadata) {
        Instant now = clock.instant();
        InventoryItem item = lockedItem(skuId);
        StockReservation reservation = reservation(orderId, skuId);
        if (reservation.getStatus() == ReservationStatus.RELEASED) return reservationResponse(reservation, item);
        reservation.release(now);
        item.release(reservation.getQuantity(), now);
        saveReservationLedger(item, reservation, LedgerOperation.RELEASE, 0, -reservation.getQuantity(),
                normalizedReason(reason, "order-release"), metadata, now);
        appendReservationEvent("StockReleased", reservation, item, metadata.correlationId(), now);
        return reservationResponse(reservation, item);
    }

    @Transactional
    public ReservationResponse confirm(UUID orderId, UUID skuId, RequestMetadata metadata) {
        Instant now = clock.instant();
        InventoryItem item = lockedItem(skuId);
        StockReservation reservation = reservation(orderId, skuId);
        if (reservation.getStatus() == ReservationStatus.CONFIRMED) return reservationResponse(reservation, item);
        reservation.confirm(now);
        item.confirm(reservation.getQuantity(), now);
        saveReservationLedger(item, reservation, LedgerOperation.CONFIRM,
                -reservation.getQuantity(), -reservation.getQuantity(),
                "order-confirmation", metadata, now);
        appendReservationEvent("StockConfirmed", reservation, item, metadata.correlationId(), now);
        return reservationResponse(reservation, item);
    }

    @Transactional(readOnly = true)
    public ReservationResponse getReservation(UUID orderId, UUID skuId) {
        StockReservation reservation = reservation(orderId, skuId);
        InventoryItem item = inventoryItems.findById(skuId).orElseThrow(() -> new InventoryNotFound(skuId));
        return reservationResponse(reservation, item);
    }

    private InventoryItem lockedItem(UUID skuId) {
        return inventoryItems.findByIdForUpdate(skuId).orElseThrow(() -> new InventoryNotFound(skuId));
    }

    private StockReservation reservation(UUID orderId, UUID skuId) {
        return reservations.findByOrderIdAndSkuId(orderId, skuId)
                .orElseThrow(() -> new ReservationNotFound(orderId, skuId));
    }

    private void saveReservationLedger(InventoryItem item, StockReservation reservation,
                                       LedgerOperation operation, long deltaOnHand, long deltaReserved,
                                       String reason, RequestMetadata metadata, Instant now) {
        ledger.save(new StockLedgerEntry(UUID.randomUUID(), item.getSkuId(), reservation.getId(), operation,
                deltaOnHand, deltaReserved, item.getOnHand(), item.getReserved(), reason, null,
                metadata.actorId(), metadata.correlationId(), now));
    }

    private void appendReservationEvent(String eventType, StockReservation reservation, InventoryItem item,
                                        UUID correlationId, Instant now) {
        appendEvent(eventType, item.getSkuId(), correlationId, now, Map.of(
                "reservationId", reservation.getId(), "orderId", reservation.getOrderId(),
                "skuId", reservation.getSkuId(), "quantity", reservation.getQuantity(),
                "status", reservation.getStatus().name(), "onHand", item.getOnHand(),
                "reserved", item.getReserved(), "available", item.available()));
    }

    private void appendEvent(String eventType, UUID aggregateId, UUID correlationId,
                             Instant now, Map<String, Object> data) {
        outbox.append(new InventoryIntegrationEventV1(
                UUID.randomUUID(), eventType, 1, aggregateId, correlationId, now, data));
    }

    private StockAdjustmentResponse repeatedAdjustment(StockLedgerEntry entry, UUID skuId,
                                                       long delta, String reason) {
        if (!entry.getSkuId().equals(skuId) || entry.getOperation() != LedgerOperation.ADJUST
                || entry.getDeltaOnHand() != delta || !entry.getReason().equals(reason.strip())) {
            throw new IdempotencyConflict("Idempotency-Key was already used with a different adjustment");
        }
        return adjustmentResponse(entry);
    }

    private StockAdjustmentResponse adjustmentResponse(StockLedgerEntry entry) {
        return new StockAdjustmentResponse(entry.getId(), entry.getSkuId(), entry.getDeltaOnHand(),
                entry.getOnHandAfter(), entry.getReservedAfter(),
                entry.getOnHandAfter() - entry.getReservedAfter(),
                entry.getCorrelationId(), entry.getOccurredAt());
    }

    private StockLedgerResponse ledgerResponse(StockLedgerEntry entry) {
        return new StockLedgerResponse(entry.getId(), entry.getSkuId(), entry.getReservationId(),
                entry.getOperation(), entry.getDeltaOnHand(), entry.getDeltaReserved(),
                entry.getOnHandAfter(), entry.getReservedAfter(), entry.getReason(), entry.getActorId(),
                entry.getCorrelationId(), entry.getOccurredAt());
    }

    private InventoryResponse inventoryResponse(InventoryItem item) {
        return new InventoryResponse(item.getSkuId(), item.getOnHand(), item.getReserved(), item.available(),
                item.getVersion(), item.getUpdatedAt());
    }

    private ReservationResponse reservationResponse(StockReservation reservation, InventoryItem item) {
        return new ReservationResponse(reservation.getId(), reservation.getOrderId(), reservation.getSkuId(),
                reservation.getQuantity(), reservation.getStatus(), reservation.getExpiresAt(),
                item.getOnHand(), item.getReserved(), item.available(), reservation.getUpdatedAt());
    }

    private void validateIdempotencyKey(String key) {
        if (key == null || key.isBlank() || key.length() > 128) {
            throw new IdempotencyConflict("Idempotency-Key must contain 1 to 128 characters");
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be non-negative and size must be between 1 and 100");
        }
    }

    private String normalizedReason(String reason, String fallback) {
        return reason == null || reason.isBlank() ? fallback : reason.strip();
    }

    public record ReservationLine(UUID skuId, long quantity) {
        public ReservationLine {
            if (skuId == null || quantity <= 0) {
                throw new IllegalArgumentException("Reservation line requires skuId and positive quantity");
            }
        }
    }

    public record BatchReservationResult(boolean completed, int reservedLineCount, String rejectionReason) {
        private static BatchReservationResult completed(int count) {
            return new BatchReservationResult(true, count, null);
        }

        private static BatchReservationResult rejected(String reason) {
            return new BatchReservationResult(false, 0, reason);
        }
    }
}
