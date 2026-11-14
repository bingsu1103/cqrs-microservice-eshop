package com.ngogia.eshop.order.query.controller;

import com.ngogia.eshop.order.query.model.OrderPageResponse;
import com.ngogia.eshop.order.query.service.AdminOrderQueryService;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminOrderQueryControllerTest {
    @Test
    void delegatesValidatedListAndDetailQueries() {
        AdminOrderQueryService queries = mock(AdminOrderQueryService.class);
        var page = new OrderPageResponse(List.of(), 0, 20, 0, 0);
        Instant from = Instant.parse("2026-11-01T00:00:00Z");
        Instant to = Instant.parse("2026-11-14T00:00:00Z");
        when(queries.list(OrderStatus.PAYMENT_PENDING, "ORD", from, to, 0, 20)).thenReturn(page);
        var controller = new AdminOrderQueryController(queries);

        assertThat(controller.list(OrderStatus.PAYMENT_PENDING, "ORD", from, to, 0, 20)).isEqualTo(page);
        UUID orderId = UUID.randomUUID();
        controller.get(orderId);

        verify(queries).get(orderId);
    }

    @Test
    void rejectsInvalidPaginationAndDateRange() {
        var controller = new AdminOrderQueryController(mock(AdminOrderQueryService.class));
        assertThatIllegalArgumentException().isThrownBy(() -> controller.list(null, null, null, null, -1, 20));
        assertThatIllegalArgumentException().isThrownBy(() -> controller.list(null, null,
                Instant.parse("2026-11-14T00:00:00Z"), Instant.parse("2026-11-01T00:00:00Z"), 0, 20));
    }
}
