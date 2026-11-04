package com.ngogia.eshop.catalog.query.controller;

import com.ngogia.eshop.catalog.query.model.ProductResponse;
import com.ngogia.eshop.catalog.query.queries.GetProductByIdQuery;
import com.ngogia.eshop.catalog.query.queries.GetProductBySlugQuery;
import com.ngogia.eshop.catalog.query.queries.ListProductsQuery;
import com.ngogia.eshop.catalog.shared.exception.ProductNotFoundException;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/catalog/products")
public class ProductQueryController {

    private final QueryGateway queryGateway;

    public ProductQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping
    public List<ProductResponse> list(
            @RequestParam(defaultValue = "ACTIVE") ProductStatus status
    ) {
        return queryGateway.query(
                new ListProductsQuery(status),
                ResponseTypes.multipleInstancesOf(ProductResponse.class)
        ).join();
    }

    @GetMapping("/{productId}")
    public ProductResponse getById(@PathVariable UUID productId) {
        return queryGateway.query(
                        new GetProductByIdQuery(productId),
                        ResponseTypes.optionalInstanceOf(ProductResponse.class)
                ).join()
                .orElseThrow(() -> new ProductNotFoundException(productId.toString()));
    }

    @GetMapping("/by-slug/{slug}")
    public ProductResponse getBySlug(@PathVariable String slug) {
        return queryGateway.query(
                        new GetProductBySlugQuery(slug),
                        ResponseTypes.optionalInstanceOf(ProductResponse.class)
                ).join()
                .orElseThrow(() -> new ProductNotFoundException(slug));
    }
}
