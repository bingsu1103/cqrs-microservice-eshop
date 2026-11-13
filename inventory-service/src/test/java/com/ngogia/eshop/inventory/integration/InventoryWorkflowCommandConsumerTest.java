package com.ngogia.eshop.inventory.integration;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class InventoryWorkflowCommandConsumerTest {
    @Test
    void deserializesAndDelegatesCommand() throws Exception {
        InventoryWorkflowService service = mock(InventoryWorkflowService.class);
        UUID commandId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        String payload = """
                {"commandId":"%s","commandType":"RELEASE_STOCK","commandVersion":1,
                 "orderId":"%s","occurredAt":"%s","data":{}}
                """.formatted(commandId, orderId, Instant.parse("2026-11-13T06:00:00Z"));

        new InventoryWorkflowCommandConsumer(new ObjectMapper(), service).consume(payload);

        verify(service).handle(argThat(command -> command.commandId().equals(commandId)
                && command.orderId().equals(orderId) && command.commandType().equals("RELEASE_STOCK")));
    }
}
