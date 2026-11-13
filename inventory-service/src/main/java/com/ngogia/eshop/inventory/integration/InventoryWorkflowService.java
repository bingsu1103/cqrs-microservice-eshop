package com.ngogia.eshop.inventory.integration;

import com.ngogia.eshop.inventory.domain.StockReservation;
import com.ngogia.eshop.inventory.event.InventoryIntegrationEventV1;
import com.ngogia.eshop.inventory.repository.StockReservationRepository;
import com.ngogia.eshop.inventory.service.InventoryOutboxService;
import com.ngogia.eshop.inventory.service.InventoryService;
import com.ngogia.eshop.inventory.service.RequestMetadata;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class InventoryWorkflowService {
    private final InventoryService inventory;
    private final StockReservationRepository reservations;
    private final InventoryCommandInboxRepository inbox;
    private final InventoryOutboxService outbox;
    private final Clock clock;

    public InventoryWorkflowService(InventoryService inventory, StockReservationRepository reservations,
                                    InventoryCommandInboxRepository inbox, InventoryOutboxService outbox,
                                    Clock clock) {
        this.inventory = inventory;
        this.reservations = reservations;
        this.inbox = inbox;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public void handle(InventoryWorkflowCommandV1 command) {
        validate(command);
        if (inbox.existsById(command.commandId())) return;
        switch (command.commandType()) {
            case "RESERVE_STOCK" -> reserve(command);
            case "CONFIRM_STOCK" -> changeExisting(command, true);
            case "RELEASE_STOCK" -> changeExisting(command, false);
            default -> throw new IllegalArgumentException("Unsupported inventory workflow command: "
                    + command.commandType());
        }
        inbox.save(new InventoryCommandInbox(command.commandId(), command.commandType(), command.orderId(),
                clock.instant()));
    }

    private void reserve(InventoryWorkflowCommandV1 command) {
        List<Line> lines = lines(command.data());
        var result = inventory.reserveAll(command.orderId(), lines.stream()
                .map(line -> new InventoryService.ReservationLine(line.skuId(), line.quantity()))
                .toList(), metadata(command));
        if (result.completed()) {
            append(command, "StockReservationCompleted", Map.of(
                    "orderId", command.orderId(), "reservedLineCount", result.reservedLineCount()));
        } else {
            append(command, "StockReservationRejected", Map.of(
                    "orderId", command.orderId(), "reason", result.rejectionReason()));
        }
    }

    private void changeExisting(InventoryWorkflowCommandV1 command, boolean confirm) {
        List<StockReservation> existing = reservations.findAllByOrderId(command.orderId());
        if (existing.isEmpty()) {
            throw new IllegalArgumentException("No inventory reservations for order " + command.orderId());
        }
        RequestMetadata metadata = metadata(command);
        for (StockReservation reservation : existing) {
            if (confirm) inventory.confirm(command.orderId(), reservation.getSkuId(), metadata);
            else inventory.release(command.orderId(), reservation.getSkuId(), "order-workflow-release", metadata);
        }
        append(command, confirm ? "StockConfirmationCompleted" : "StockReleaseCompleted",
                Map.of("orderId", command.orderId(), "reservationCount", existing.size()));
    }

    private void append(InventoryWorkflowCommandV1 command, String eventType, Map<String, Object> data) {
        outbox.append(new InventoryIntegrationEventV1(UUID.randomUUID(), eventType, 1, command.orderId(),
                command.commandId(), clock.instant(), data));
    }

    private static RequestMetadata metadata(InventoryWorkflowCommandV1 command) {
        return new RequestMetadata("order-saga", command.commandId());
    }

    private static List<Line> lines(JsonNode data) {
        JsonNode values = data.get("lines");
        if (values == null || !values.isArray() || values.isEmpty()) {
            throw new IllegalArgumentException("RESERVE_STOCK requires non-empty lines");
        }
        List<Line> result = new ArrayList<>();
        HashSet<UUID> skus = new HashSet<>();
        for (JsonNode value : values) {
            UUID skuId = requiredUuid(value, "skuId");
            long quantity = requiredLong(value, "quantity");
            if (!skus.add(skuId)) throw new IllegalArgumentException("RESERVE_STOCK SKU must be unique");
            result.add(new Line(skuId, quantity));
        }
        return List.copyOf(result);
    }

    private static UUID requiredUuid(JsonNode data, String field) {
        JsonNode value = data.get(field);
        if (value == null || !value.isString()) throw new IllegalArgumentException(field + " is required");
        return UUID.fromString(value.asString());
    }

    private static long requiredLong(JsonNode data, String field) {
        JsonNode value = data.get(field);
        if (value == null || !value.isIntegralNumber() || value.asLong() <= 0) {
            throw new IllegalArgumentException(field + " must be positive");
        }
        return value.asLong();
    }

    private static void validate(InventoryWorkflowCommandV1 command) {
        if (command == null || command.commandId() == null || command.orderId() == null
                || command.commandType() == null || command.commandType().isBlank()
                || command.commandVersion() != 1 || command.data() == null) {
            throw new IllegalArgumentException("Invalid inventory workflow command envelope");
        }
    }

    private record Line(UUID skuId, long quantity) {
    }
}
