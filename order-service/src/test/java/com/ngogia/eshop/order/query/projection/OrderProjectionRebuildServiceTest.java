package com.ngogia.eshop.order.query.projection;

import com.mongodb.MongoNamespace;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.RenameCollectionOptions;
import com.ngogia.eshop.order.command.event.OrderCancellationStartedEvent;
import com.ngogia.eshop.order.command.event.OrderCancelledEvent;
import com.ngogia.eshop.order.command.event.OrderConfirmedEvent;
import com.ngogia.eshop.order.command.event.OrderPlacedEvent;
import com.ngogia.eshop.order.command.event.PaymentFailedEvent;
import com.ngogia.eshop.order.command.event.PaymentPendingEvent;
import com.ngogia.eshop.order.command.event.PaymentRecoveryRequiredEvent;
import com.ngogia.eshop.order.command.event.PaymentRefundedEvent;
import com.ngogia.eshop.order.command.event.PaymentSucceededEvent;
import com.ngogia.eshop.order.command.event.StockReservedEvent;
import com.ngogia.eshop.order.command.model.OrderLineSnapshot;
import com.ngogia.eshop.order.command.model.ShippingAddress;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.axonframework.config.EventProcessingConfiguration;
import org.axonframework.eventhandling.EventProcessor;
import org.axonframework.eventhandling.GenericDomainEventMessage;
import org.axonframework.eventhandling.GenericTrackedDomainEventMessage;
import org.axonframework.eventhandling.GlobalSequenceTrackingToken;
import org.axonframework.eventhandling.TrackingEventStream;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexOperations;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderProjectionRebuildServiceTest {
    private static final UUID ORDER_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final Instant NOW = Instant.parse("2026-11-13T06:00:00Z");

    @Test
    void rebuildsShadowCollectionFromEventStoreAndRestartsProcessor() throws Exception {
        EventStore events = mock(EventStore.class);
        EventProcessingConfiguration processing = mock(EventProcessingConfiguration.class);
        EventProcessor processor = mock(EventProcessor.class);
        TrackingEventStream stream = mock(TrackingEventStream.class);
        MongoTemplate mongo = mock(MongoTemplate.class);
        MongoDatabase database = mock(MongoDatabase.class);
        @SuppressWarnings("unchecked") MongoCollection<Document> shadow = mock(MongoCollection.class);
        IndexOperations indexes = mock(IndexOperations.class);
        var token0 = new GlobalSequenceTrackingToken(0);
        var token1 = new GlobalSequenceTrackingToken(1);
        var placed = new GenericTrackedDomainEventMessage<>(token0,
                new GenericDomainEventMessage<>("Order", ORDER_ID.toString(), 0, placed()));
        var reserved = new GenericTrackedDomainEventMessage<>(token1,
                new GenericDomainEventMessage<>("Order", ORDER_ID.toString(), 1,
                        new StockReservedEvent(ORDER_ID, NOW.plusSeconds(1))));
        when(processing.eventProcessor("order-projection")).thenReturn(Optional.of(processor));
        when(processor.isRunning()).thenReturn(true, false);
        when(events.createHeadToken()).thenReturn(token1);
        when(events.openStream(isNull())).thenReturn(stream);
        when(stream.hasNextAvailable(5, TimeUnit.SECONDS)).thenReturn(true, true);
        doReturn(placed, reserved).when(stream).nextAvailable();
        when(mongo.indexOps(anyString())).thenReturn(indexes);
        when(mongo.getDb()).thenReturn(database);
        when(database.getName()).thenReturn("order_read");
        when(mongo.getCollection(anyString())).thenReturn(shadow);

        var response = new OrderProjectionRebuildService(events, processing, mongo).rebuild();

        assertThat(response.orders()).isEqualTo(1);
        assertThat(response.replayedEvents()).isEqualTo(2);
        verify(processor).shutDown();
        verify(processor).start();
        verify(mongo).insert(any(java.util.Collection.class), anyString());
        verify(shadow).renameCollection(any(MongoNamespace.class), any(RenameCollectionOptions.class));
    }

    @Test
    void replaysEveryOrderProjectionTransition() {
        var service = new OrderProjectionRebuildService(null, null, null);
        var state = new OrderProjectionRebuildService.ReplayState();
        service.apply(state, placed(), 0);
        service.apply(state, new StockReservedEvent(ORDER_ID, NOW.plusSeconds(1)), 1);
        service.apply(state, new PaymentPendingEvent(ORDER_ID, "https://pay", NOW.plusSeconds(2)), 2);
        service.apply(state, new PaymentSucceededEvent(ORDER_ID, "pay-1", NOW.plusSeconds(3)), 3);
        service.apply(state, new PaymentRefundedEvent(ORDER_ID, UUID.randomUUID(), 10_000,
                10_000, false, "refund-1", NOW.plusSeconds(4)), 4);
        service.apply(state, new OrderConfirmedEvent(ORDER_ID, NOW.plusSeconds(5)), 5);
        service.apply(state, new PaymentRefundedEvent(ORDER_ID, UUID.randomUUID(), 120_000,
                130_000, true, "refund-2", NOW.plusSeconds(6)), 6);

        var rebuilt = state.orders().get(ORDER_ID);
        assertThat(rebuilt.status()).isEqualTo(OrderStatus.REFUNDED);
        assertThat(rebuilt.paymentUrl()).isEqualTo("https://pay");
        assertThat(rebuilt.paymentReference()).isEqualTo("pay-1");
        assertThat(rebuilt.refundedAmount()).isEqualTo(130_000);
        assertThat(rebuilt.lastRefundReference()).isEqualTo("refund-2");
        assertThat(rebuilt.aggregateVersion()).isEqualTo(6);

        var failedState = new OrderProjectionRebuildService.ReplayState();
        service.apply(failedState, placed(), 0);
        service.apply(failedState, new PaymentFailedEvent(ORDER_ID, "declined", NOW.plusSeconds(1)), 1);
        service.apply(failedState, new OrderCancellationStartedEvent(ORDER_ID, "timeout", NOW.plusSeconds(2)), 2);
        service.apply(failedState, new OrderCancelledEvent(ORDER_ID, NOW.plusSeconds(3)), 3);
        service.apply(failedState, new PaymentRecoveryRequiredEvent(
                ORDER_ID, "late-pay", "late success", NOW.plusSeconds(4)), 4);
        var recovery = failedState.orders().get(ORDER_ID);
        assertThat(recovery.status()).isEqualTo(OrderStatus.PAYMENT_RECOVERY_REQUIRED);
        assertThat(recovery.failureReason()).isEqualTo("late success");
        assertThat(recovery.cancellationReason()).isEqualTo("timeout");
    }

    @Test
    void rejectsTransitionWithoutOrderPlacedEvent() {
        var service = new OrderProjectionRebuildService(null, null, null);
        var state = new OrderProjectionRebuildService.ReplayState();
        assertThatThrownBy(() -> service.apply(state,
                new StockReservedEvent(ORDER_ID, NOW), 1)).hasMessageContaining("Missing OrderPlacedEvent");
    }

    @Test
    void restoresLiveCollectionWhenShadowRenameFails() {
        MongoTemplate mongo = mock(MongoTemplate.class);
        MongoDatabase database = mock(MongoDatabase.class);
        @SuppressWarnings("unchecked") MongoCollection<Document> live = mock(MongoCollection.class);
        @SuppressWarnings("unchecked") MongoCollection<Document> shadow = mock(MongoCollection.class);
        @SuppressWarnings("unchecked") MongoCollection<Document> backup = mock(MongoCollection.class);
        when(mongo.getDb()).thenReturn(database);
        when(database.getName()).thenReturn("order_read");
        when(mongo.collectionExists("live")).thenReturn(true);
        when(mongo.collectionExists("backup")).thenReturn(true);
        when(mongo.getCollection("live")).thenReturn(live);
        when(mongo.getCollection("shadow")).thenReturn(shadow);
        when(mongo.getCollection("backup")).thenReturn(backup);
        doThrow(new IllegalStateException("rename failed"))
                .when(shadow).renameCollection(any(MongoNamespace.class), any(RenameCollectionOptions.class));
        var service = new OrderProjectionRebuildService(null, null, mongo);

        assertThatThrownBy(() -> service.swap("live", "shadow", "backup"))
                .hasMessage("rename failed");
        verify(backup).renameCollection(eq(new MongoNamespace("order_read", "live")),
                any(RenameCollectionOptions.class));
    }

    @Test
    void releasesLockWhenProcessorIsMissing() {
        EventProcessingConfiguration processing = mock(EventProcessingConfiguration.class);
        when(processing.eventProcessor("order-projection")).thenReturn(Optional.empty());
        var service = new OrderProjectionRebuildService(mock(EventStore.class), processing, mock(MongoTemplate.class));

        assertThatThrownBy(service::rebuild).hasMessageContaining("Missing event processor");
        assertThatThrownBy(service::rebuild).hasMessageContaining("Missing event processor");
    }

    private static OrderPlacedEvent placed() {
        var line = new OrderLineSnapshot(UUID.randomUUID(), UUID.randomUUID(), "Keyboard", "KB-1",
                Map.of(), 100_000, "VND", 1);
        var address = new ShippingAddress("A", "0900", "Line", "", "Ward", "District", "Province", "VN");
        return new OrderPlacedEvent(ORDER_ID, "ORD-1", "customer-1", "key", List.of(line), address,
                100_000, 30_000, 0, 130_000, "VND", OrderStatus.PENDING, NOW);
    }
}
