package com.ngogia.eshop.order.query.controller;

import com.ngogia.eshop.order.query.model.OrderProjectionRebuildResponse;
import com.ngogia.eshop.order.query.projection.OrderProjectionRebuildService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderProjectionAdminControllerTest {
    @Test
    void delegatesRebuild() {
        OrderProjectionRebuildService service = mock(OrderProjectionRebuildService.class);
        var expected = new OrderProjectionRebuildResponse(4, 20);
        when(service.rebuild()).thenReturn(expected);

        assertThat(new OrderProjectionAdminController(service).rebuild()).isEqualTo(expected);
    }
}
