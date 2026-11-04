package com.ngogia.eshop.catalog.query.controller;

import com.ngogia.eshop.catalog.query.model.ProductResponse;
import com.ngogia.eshop.catalog.query.model.ProductPageResponse;
import com.ngogia.eshop.catalog.query.model.ProductSort;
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
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/catalog/products")
@Validated
public class ProductQueryController {

    private final QueryGateway queryGateway;

    public ProductQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping
    public ProductPageResponse list(
            @RequestParam(required = false) UUID brandId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) @Min(0) Long minPrice,
            @RequestParam(required = false) @Min(0) Long maxPrice,
            @RequestParam(required = false) @Size(max = 100) String keyword,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "UPDATED_DESC") ProductSort sort
    ) {
        return queryGateway.query(
                new ListProductsQuery(
                        ProductStatus.ACTIVE, brandId, categoryId, minPrice, maxPrice,
                        keyword, page, size, sort
                ),
                ResponseTypes.instanceOf(ProductPageResponse.class)
        ).join();
    }

    @GetMapping("/{productId}")
    public ProductResponse getById(@PathVariable UUID productId) {
        return queryGateway.query(
                        new GetProductByIdQuery(productId, ProductStatus.ACTIVE),
                        ResponseTypes.optionalInstanceOf(ProductResponse.class)
                ).join()
                .orElseThrow(() -> new ProductNotFoundException(productId.toString()));
    }

    @GetMapping("/by-slug/{slug}")
    public ProductResponse getBySlug(@PathVariable String slug) {
        return queryGateway.query(
                        new GetProductBySlugQuery(slug, ProductStatus.ACTIVE),
                        ResponseTypes.optionalInstanceOf(ProductResponse.class)
                ).join()
                .orElseThrow(() -> new ProductNotFoundException(slug));
    }
}
