package com.ngogia.eshop.order.query.service;

import com.ngogia.eshop.order.command.controller.OrderNotFound;
import com.ngogia.eshop.order.query.data.OrderView;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminOrderQueryServiceTest {
    @Test
    void buildsBoundedAdminFiltersAndMapsThePage() {
        MongoTemplate mongo = mock(MongoTemplate.class);
        OrderView view = mock(OrderView.class);
        UUID orderId = UUID.randomUUID();
        when(view.orderId()).thenReturn(orderId);
        when(mongo.count(any(Query.class), eq(OrderView.class))).thenReturn(1L);
        when(mongo.find(any(Query.class), eq(OrderView.class))).thenReturn(List.of(view));
        var service = new AdminOrderQueryService(mongo);

        var response = service.list(OrderStatus.PAYMENT_PENDING, orderId.toString(),
                Instant.parse("2026-11-01T00:00:00Z"), Instant.parse("2026-11-14T00:00:00Z"), 0, 20);

        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.content()).singleElement().extracting(item -> item.orderId()).isEqualTo(orderId);
        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        verify(mongo).count(query.capture(), eq(OrderView.class));
        var queryObject = query.getValue().getQueryObject();
        assertThat(queryObject).containsKey("$and");
        assertThat(queryObject.toString())
                .contains("PAYMENT_PENDING", "createdAt", "orderNumber", "orderId");
    }

    @Test
    void readsKnownOrderAndRejectsMissingProjection() {
        MongoTemplate mongo = mock(MongoTemplate.class);
        UUID known = UUID.randomUUID();
        OrderView view = mock(OrderView.class);
        when(view.orderId()).thenReturn(known);
        when(mongo.findById(known, OrderView.class)).thenReturn(view);
        var service = new AdminOrderQueryService(mongo);

        assertThat(service.get(known).orderId()).isEqualTo(known);
        UUID missing = UUID.randomUUID();
        assertThatThrownBy(() -> service.get(missing)).isInstanceOf(OrderNotFound.class);
    }
}
