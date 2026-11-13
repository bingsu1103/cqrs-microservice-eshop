package com.ngogia.eshop.inventory.integration;

import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

public record InventoryWorkflowCommandV1(UUID commandId, String commandType, int commandVersion,
                                         UUID orderId, Instant occurredAt, JsonNode data) {
}
