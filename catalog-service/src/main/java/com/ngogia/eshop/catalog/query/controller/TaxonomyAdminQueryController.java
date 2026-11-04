package com.ngogia.eshop.catalog.query.controller;

import com.ngogia.eshop.catalog.query.model.TaxonomyResponse;
import com.ngogia.eshop.catalog.query.queries.ListTaxonomiesQuery;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
public class TaxonomyAdminQueryController {
    private final QueryGateway queryGateway;

    public TaxonomyAdminQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping("/brands")
    List<TaxonomyResponse> brands() {
        return list(TaxonomyType.BRAND);
    }

    @GetMapping("/categories")
    List<TaxonomyResponse> categories() {
        return list(TaxonomyType.CATEGORY);
    }

    private List<TaxonomyResponse> list(TaxonomyType type) {
        return queryGateway.query(
                new ListTaxonomiesQuery(type, null),
                ResponseTypes.multipleInstancesOf(TaxonomyResponse.class)
        ).join();
    }
}
