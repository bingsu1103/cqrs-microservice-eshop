package com.ngogia.eshop.order.query.projection;

import com.mongodb.MongoNamespace;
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
import com.ngogia.eshop.order.query.data.OrderView;
import com.ngogia.eshop.order.query.model.OrderProjectionRebuildResponse;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.axonframework.config.EventProcessingConfiguration;
import org.axonframework.eventhandling.DomainEventMessage;
import org.axonframework.eventhandling.EventProcessor;
import org.axonframework.eventhandling.TrackingToken;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class OrderProjectionRebuildService {
    private static final String PROCESSOR = "order-projection";
    private static final String COLLECTION = "order_views";

    private final EventStore eventStore;
    private final EventProcessingConfiguration eventProcessing;
    private final MongoTemplate mongo;
    private final ReentrantLock rebuildLock = new ReentrantLock();

    public OrderProjectionRebuildService(EventStore eventStore,
                                         EventProcessingConfiguration eventProcessing,
                                         MongoTemplate mongo) {
        this.eventStore = eventStore;
        this.eventProcessing = eventProcessing;
        this.mongo = mongo;
    }

    public OrderProjectionRebuildResponse rebuild() {
        if (!rebuildLock.tryLock()) {
            throw new IllegalStateException("Order projection rebuild is already running");
        }
        EventProcessor processor = null;
        boolean wasRunning = false;
        String suffix = UUID.randomUUID().toString().replace("-", "");
        String shadow = COLLECTION + "_shadow_" + suffix;
        try {
            processor = requiredProcessor();
            wasRunning = processor.isRunning();
            if (wasRunning) processor.shutDown();
            TrackingToken snapshotHead = eventStore.createHeadToken();
            ReplayState state = replayUntil(snapshotHead);
            writeShadow(shadow, state);
            swap(COLLECTION, shadow, COLLECTION + "_backup_" + suffix);
            return new OrderProjectionRebuildResponse(state.orders.size(), state.replayedEvents);
        } finally {
            dropIfExists(shadow);
            if (processor != null && wasRunning && !processor.isRunning()) processor.start();
            rebuildLock.unlock();
        }
    }

    private ReplayState replayUntil(TrackingToken snapshotHead) {
        ReplayState state = new ReplayState();
        if (snapshotHead == null) return state;
        try (var stream = eventStore.openStream(null)) {
            while (stream.hasNextAvailable(5, TimeUnit.SECONDS)) {
                var tracked = stream.nextAvailable();
                if (tracked instanceof DomainEventMessage<?> domain) {
                    apply(state, domain.getPayload(), domain.getSequenceNumber());
                    state.replayedEvents++;
                }
                if (tracked.trackingToken().samePositionAs(snapshotHead)) break;
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Order projection rebuild was interrupted", exception);
        }
        return state;
    }

    void apply(ReplayState state, Object payload, long version) {
        if (payload instanceof OrderPlacedEvent event) {
            state.orders.put(event.orderId(), new OrderView(event.orderId(), event.orderNumber(), event.customerId(),
                    event.lines(), event.shippingAddress(), event.subtotalAmount(), event.shippingFee(),
                    event.discountAmount(), event.totalAmount(), event.currency(), event.status(), null, null,
                    0, null, null, null, version, event.occurredAt(), event.occurredAt()));
        } else if (payload instanceof StockReservedEvent event) {
            update(state, event.orderId(), version, OrderStatus.STOCK_RESERVED, event.occurredAt(),
                    null, null, null, null, null, null);
        } else if (payload instanceof PaymentPendingEvent event) {
            update(state, event.orderId(), version, OrderStatus.PAYMENT_PENDING, event.occurredAt(),
                    event.paymentUrl(), null, null, null, null, null);
        } else if (payload instanceof PaymentSucceededEvent event) {
            update(state, event.orderId(), version, OrderStatus.PAID, event.occurredAt(),
                    null, event.paymentReference(), null, null, null, null);
        } else if (payload instanceof PaymentFailedEvent event) {
            update(state, event.orderId(), version, OrderStatus.PAYMENT_FAILED, event.occurredAt(),
                    null, null, event.reason(), null, null, null);
        } else if (payload instanceof PaymentRefundedEvent event) {
            update(state, event.orderId(), version,
                    event.fullyRefunded() ? OrderStatus.REFUNDED : null, event.occurredAt(),
                    null, null, null, null, event.cumulativeRefundedAmount(), event.providerRefundId());
        } else if (payload instanceof PaymentRecoveryRequiredEvent event) {
            update(state, event.orderId(), version, OrderStatus.PAYMENT_RECOVERY_REQUIRED, event.occurredAt(),
                    null, event.paymentReference(), event.reason(), null, null, null);
        } else if (payload instanceof OrderConfirmedEvent event) {
            update(state, event.orderId(), version, OrderStatus.CONFIRMED, event.occurredAt(),
                    null, null, null, null, null, null);
        } else if (payload instanceof OrderCancellationStartedEvent event) {
            update(state, event.orderId(), version, OrderStatus.CANCELLING, event.occurredAt(),
                    null, null, null, event.reason(), null, null);
        } else if (payload instanceof OrderCancelledEvent event) {
            update(state, event.orderId(), version, OrderStatus.CANCELLED, event.occurredAt(),
                    null, null, null, null, null, null);
        }
    }

    private static void update(ReplayState state, UUID orderId, long version, OrderStatus status,
                               java.time.Instant updatedAt, String paymentUrl, String paymentReference,
                               String failureReason, String cancellationReason, Long refundedAmount,
                               String lastRefundReference) {
        OrderView current = state.orders.get(orderId);
        if (current == null) throw new IllegalStateException("Missing OrderPlacedEvent for " + orderId);
        state.orders.put(orderId, new OrderView(current.orderId(), current.orderNumber(), current.customerId(),
                current.lines(), current.shippingAddress(), current.subtotalAmount(), current.shippingFee(),
                current.discountAmount(), current.totalAmount(), current.currency(),
                status == null ? current.status() : status,
                paymentUrl == null ? current.paymentUrl() : paymentUrl,
                paymentReference == null ? current.paymentReference() : paymentReference,
                refundedAmount == null ? current.refundedAmount() : refundedAmount,
                lastRefundReference == null ? current.lastRefundReference() : lastRefundReference,
                failureReason == null ? current.failureReason() : failureReason,
                cancellationReason == null ? current.cancellationReason() : cancellationReason,
                version, current.createdAt(), updatedAt));
    }

    private void writeShadow(String shadow, ReplayState state) {
        mongo.createCollection(shadow);
        if (!state.orders.isEmpty()) mongo.insert(state.orders.values(), shadow);
        mongo.indexOps(shadow).ensureIndex(new Index().on("customerId", Sort.Direction.ASC)
                .on("createdAt", Sort.Direction.DESC));
        mongo.indexOps(shadow).ensureIndex(new Index().on("status", Sort.Direction.ASC)
                .on("updatedAt", Sort.Direction.ASC));
    }

    void swap(String live, String shadow, String backup) {
        boolean hadLive = mongo.collectionExists(live);
        if (hadLive) rename(live, backup, true);
        try {
            rename(shadow, live, true);
        } catch (RuntimeException exception) {
            if (hadLive && mongo.collectionExists(backup)) rename(backup, live, true);
            throw exception;
        }
        dropIfExists(backup);
    }

    private void rename(String source, String target, boolean dropTarget) {
        mongo.getCollection(source).renameCollection(
                new MongoNamespace(mongo.getDb().getName(), target),
                new RenameCollectionOptions().dropTarget(dropTarget));
    }

    private void dropIfExists(String name) {
        if (mongo.collectionExists(name)) mongo.dropCollection(name);
    }

    private EventProcessor requiredProcessor() {
        return eventProcessing.eventProcessor(PROCESSOR)
                .orElseThrow(() -> new IllegalStateException("Missing event processor: " + PROCESSOR));
    }

    static final class ReplayState {
        private final Map<UUID, OrderView> orders = new LinkedHashMap<>();
        private long replayedEvents;

        Map<UUID, OrderView> orders() {
            return orders;
        }
    }
}
