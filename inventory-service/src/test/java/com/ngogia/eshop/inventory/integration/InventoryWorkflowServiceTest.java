package com.ngogia.eshop.inventory.integration;

import com.ngogia.eshop.inventory.domain.StockReservation;
import com.ngogia.eshop.inventory.event.InventoryIntegrationEventV1;
import com.ngogia.eshop.inventory.repository.StockReservationRepository;
import com.ngogia.eshop.inventory.service.InventoryOutboxService;
import com.ngogia.eshop.inventory.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class InventoryWorkflowServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-13T06:00:00Z");
    private static final UUID ORDER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID SKU_1 = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID SKU_2 = UUID.fromString("20000000-0000-0000-0000-000000000002");
    private final ObjectMapper mapper = new ObjectMapper();
    private final InventoryService inventory = mock(InventoryService.class);
    private final StockReservationRepository reservations = mock(StockReservationRepository.class);
    private final InventoryCommandInboxRepository inbox = mock(InventoryCommandInboxRepository.class);
    private final InventoryOutboxService outbox = mock(InventoryOutboxService.class);
    private final InventoryWorkflowService service = new InventoryWorkflowService(
            inventory, reservations, inbox, outbox, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void reservesEveryLineAndPublishesBatchCompletion() throws Exception {
        var command = command("RESERVE_STOCK", """
                {"lines":[{"skuId":"%s","quantity":2},{"skuId":"%s","quantity":1}]}
                """.formatted(SKU_1, SKU_2));
        when(inventory.reserveAll(org.mockito.ArgumentMatchers.eq(ORDER_ID), any(), any()))
                .thenReturn(new InventoryService.BatchReservationResult(true, 2, null));

        service.handle(command);

        ArgumentCaptor<List<InventoryService.ReservationLine>> lines = ArgumentCaptor.forClass(List.class);
        verify(inventory).reserveAll(org.mockito.ArgumentMatchers.eq(ORDER_ID), lines.capture(), any());
        assertThat(lines.getValue()).containsExactly(
                new InventoryService.ReservationLine(SKU_1, 2),
                new InventoryService.ReservationLine(SKU_2, 1));
        ArgumentCaptor<InventoryIntegrationEventV1> event = ArgumentCaptor.forClass(InventoryIntegrationEventV1.class);
        verify(outbox).append(event.capture());
        assertThat(event.getValue().eventType()).isEqualTo("StockReservationCompleted");
        assertThat(event.getValue().data()).containsEntry("orderId", ORDER_ID)
                .containsEntry("reservedLineCount", 2);
        verify(inbox).save(any(InventoryCommandInbox.class));
    }

    @Test
    void compensatesEarlierLinesAndPublishesRejection() throws Exception {
        var command = command("RESERVE_STOCK", """
                {"lines":[{"skuId":"%s","quantity":2},{"skuId":"%s","quantity":99}]}
                """.formatted(SKU_1, SKU_2));
        when(inventory.reserveAll(org.mockito.ArgumentMatchers.eq(ORDER_ID), any(), any()))
                .thenReturn(new InventoryService.BatchReservationResult(false, 0, "Insufficient stock"));

        service.handle(command);

        ArgumentCaptor<InventoryIntegrationEventV1> event = ArgumentCaptor.forClass(InventoryIntegrationEventV1.class);
        verify(outbox).append(event.capture());
        assertThat(event.getValue().eventType()).isEqualTo("StockReservationRejected");
        assertThat(event.getValue().data().get("reason").toString()).contains("Insufficient stock");
    }

    @Test
    void confirmsAndReleasesAllExistingReservations() throws Exception {
        StockReservation first = reservation(SKU_1);
        StockReservation second = reservation(SKU_2);
        when(reservations.findAllByOrderId(ORDER_ID)).thenReturn(List.of(first, second));

        service.handle(command("CONFIRM_STOCK", "{}"));
        verify(inventory).confirm(org.mockito.ArgumentMatchers.eq(ORDER_ID),
                org.mockito.ArgumentMatchers.eq(SKU_1), any());
        verify(inventory).confirm(org.mockito.ArgumentMatchers.eq(ORDER_ID),
                org.mockito.ArgumentMatchers.eq(SKU_2), any());

        service.handle(command("RELEASE_STOCK", "{}"));
        verify(inventory).release(org.mockito.ArgumentMatchers.eq(ORDER_ID),
                org.mockito.ArgumentMatchers.eq(SKU_1),
                org.mockito.ArgumentMatchers.eq("order-workflow-release"), any());
        verify(outbox, org.mockito.Mockito.times(2)).append(any(InventoryIntegrationEventV1.class));
    }

    @Test
    void ignoresInboxReplayAndRejectsInvalidCommands() throws Exception {
        var replay = command("RESERVE_STOCK", """
                {"lines":[{"skuId":"%s","quantity":1}]}
                """.formatted(SKU_1));
        when(inbox.existsById(replay.commandId())).thenReturn(true);
        service.handle(replay);
        verifyNoInteractions(inventory, outbox);
        verify(inbox, never()).save(any());

        assertThatThrownBy(() -> service.handle(new InventoryWorkflowCommandV1(
                null, "RESERVE_STOCK", 1, ORDER_ID, NOW, mapper.readTree("{}"))))
                .hasMessageContaining("Invalid");
        assertThatThrownBy(() -> service.handle(command("UNKNOWN", "{}")))
                .hasMessageContaining("Unsupported");
        assertThatThrownBy(() -> service.handle(command("RESERVE_STOCK", "{\"lines\":[]}")))
                .hasMessageContaining("non-empty");
    }

    @Test
    void rejectsConfirmWithoutReservations() throws Exception {
        when(reservations.findAllByOrderId(ORDER_ID)).thenReturn(List.of());
        assertThatThrownBy(() -> service.handle(command("CONFIRM_STOCK", "{}")))
                .hasMessageContaining("No inventory reservations");
    }

    private InventoryWorkflowCommandV1 command(String type, String data) throws Exception {
        return new InventoryWorkflowCommandV1(UUID.randomUUID(), type, 1, ORDER_ID, NOW,
                mapper.readTree(data));
    }

    private StockReservation reservation(UUID skuId) {
        StockReservation reservation = mock(StockReservation.class);
        when(reservation.getSkuId()).thenReturn(skuId);
        return reservation;
    }
}
