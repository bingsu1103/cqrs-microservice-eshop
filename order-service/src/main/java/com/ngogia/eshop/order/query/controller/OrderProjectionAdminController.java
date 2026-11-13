package com.ngogia.eshop.order.query.controller;

import com.ngogia.eshop.order.query.model.OrderProjectionRebuildResponse;
import com.ngogia.eshop.order.query.projection.OrderProjectionRebuildService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/orders/projections")
public class OrderProjectionAdminController {
    private final OrderProjectionRebuildService rebuildService;

    public OrderProjectionAdminController(OrderProjectionRebuildService rebuildService) {
        this.rebuildService = rebuildService;
    }

    @PostMapping("/rebuild")
    public OrderProjectionRebuildResponse rebuild() {
        return rebuildService.rebuild();
    }
}
