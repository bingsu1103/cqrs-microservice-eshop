package com.ngogia.eshop.catalog.query.controller;

import com.ngogia.eshop.catalog.query.model.TaxonomyResponse;
import com.ngogia.eshop.catalog.query.queries.GetTaxonomyBySlugQuery;
import com.ngogia.eshop.catalog.query.queries.ListTaxonomiesQuery;
import com.ngogia.eshop.catalog.shared.exception.ProductNotFoundException;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog")
public class TaxonomyQueryController {

    private final QueryGateway queryGateway;

    public TaxonomyQueryController(QueryGateway queryGateway) {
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

    @GetMapping("/brands/{slug}")
    TaxonomyResponse brand(@PathVariable String slug) {
        return bySlug(TaxonomyType.BRAND, slug);
    }

    @GetMapping("/categories/{slug}")
    TaxonomyResponse category(@PathVariable String slug) {
        return bySlug(TaxonomyType.CATEGORY, slug);
    }

    private List<TaxonomyResponse> list(TaxonomyType type) {
        return queryGateway.query(
                new ListTaxonomiesQuery(type, ProductStatus.ACTIVE),
                ResponseTypes.multipleInstancesOf(TaxonomyResponse.class)
        ).join();
    }

    private TaxonomyResponse bySlug(TaxonomyType type, String slug) {
        return queryGateway.query(
                new GetTaxonomyBySlugQuery(type, slug, ProductStatus.ACTIVE),
                ResponseTypes.optionalInstanceOf(TaxonomyResponse.class)
        ).join().orElseThrow(() -> new ProductNotFoundException(type + " slug " + slug));
    }
}
