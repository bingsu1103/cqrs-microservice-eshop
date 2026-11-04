package com.ngogia.eshop.catalog.query.controller;

import com.ngogia.eshop.catalog.query.model.ProjectionRebuildResponse;
import com.ngogia.eshop.catalog.query.projection.CatalogProjectionRebuildService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/catalog/projections")
public class CatalogProjectionAdminController {
    private final CatalogProjectionRebuildService rebuildService;

    public CatalogProjectionAdminController(CatalogProjectionRebuildService rebuildService) {
        this.rebuildService = rebuildService;
    }

    @PostMapping("/rebuild")
    ProjectionRebuildResponse rebuild() {
        return rebuildService.rebuild();
    }
}
