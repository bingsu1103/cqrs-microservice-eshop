package com.ngogia.eshop.catalog.query.controller;

import com.ngogia.eshop.catalog.query.model.ProductPageResponse;
import com.ngogia.eshop.catalog.query.model.ProductResponse;
import com.ngogia.eshop.catalog.query.model.ProductSort;
import com.ngogia.eshop.catalog.query.queries.GetProductByIdQuery;
import com.ngogia.eshop.catalog.query.queries.ListProductsQuery;
import com.ngogia.eshop.catalog.shared.exception.ProductNotFoundException;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/catalog/products")
@Validated
public class ProductAdminQueryController {

    private final QueryGateway queryGateway;

    public ProductAdminQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping
    public ProductPageResponse list(
            @RequestParam(required = false) ProductStatus status,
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
                        status, brandId, categoryId, minPrice, maxPrice, keyword, page, size, sort
                ),
                ResponseTypes.instanceOf(ProductPageResponse.class)
        ).join();
    }

    @GetMapping("/{productId}")
    public ProductResponse get(@PathVariable UUID productId) {
        return queryGateway.query(new GetProductByIdQuery(productId, null),
                        ResponseTypes.optionalInstanceOf(ProductResponse.class))
                .join().orElseThrow(() -> new ProductNotFoundException(productId.toString()));
    }
}
