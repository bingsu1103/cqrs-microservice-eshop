package com.ngogia.eshop.catalog.query.controller;

import com.ngogia.eshop.catalog.query.model.ProductResponse;
import com.ngogia.eshop.catalog.query.model.ProductPageResponse;
import com.ngogia.eshop.catalog.query.model.ProductSort;
import com.ngogia.eshop.catalog.query.queries.GetProductByIdQuery;
import com.ngogia.eshop.catalog.query.queries.GetProductBySlugQuery;
import com.ngogia.eshop.catalog.query.queries.ListProductsQuery;
import com.ngogia.eshop.catalog.shared.exception.ProductNotFoundException;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import org.mockito.ArgumentCaptor;

@ExtendWith(MockitoExtension.class)
class ProductQueryControllerTest {

    @Mock
    private QueryGateway queryGateway;

    @Test
    void returnsListAndProductDetailsFromQueryGateway() {
        ProductResponse product = product();
        when(queryGateway.query(isA(ListProductsQuery.class), any(ResponseType.class)))
                .thenReturn((CompletableFuture) CompletableFuture.completedFuture(
                        new ProductPageResponse(List.of(product), 0, 20, 1, 1)
                ));
        when(queryGateway.query(isA(GetProductByIdQuery.class), any(ResponseType.class)))
                .thenReturn((CompletableFuture) CompletableFuture.completedFuture(Optional.of(product)));
        when(queryGateway.query(isA(GetProductBySlugQuery.class), any(ResponseType.class)))
                .thenReturn((CompletableFuture) CompletableFuture.completedFuture(Optional.of(product)));
        ProductQueryController controller = new ProductQueryController(queryGateway);

        assertThat(controller.list(null, null, null, null, null, 0, 20, ProductSort.UPDATED_DESC).items())
                .containsExactly(product);
        assertThat(controller.getById(product.productId())).isEqualTo(product);
        assertThat(controller.getBySlug(product.slug())).isEqualTo(product);

        ArgumentCaptor<ListProductsQuery> captor = ArgumentCaptor.forClass(ListProductsQuery.class);
        verify(queryGateway).query(captor.capture(), any(ResponseType.class));
        assertThat(captor.getValue().status()).isEqualTo(ProductStatus.ACTIVE);
    }

    @Test
    void returnsNotFoundWhenProjectionDoesNotExist() {
        when(queryGateway.query(isA(GetProductByIdQuery.class), any(ResponseType.class)))
                .thenReturn((CompletableFuture) CompletableFuture.completedFuture(Optional.empty()));
        ProductQueryController controller = new ProductQueryController(queryGateway);

        assertThatThrownBy(() -> controller.getById(UUID.randomUUID()))
                .isInstanceOf(ProductNotFoundException.class);
    }

    private ProductResponse product() {
        return new ProductResponse(
                UUID.randomUUID(), "Keyboard", "keyboard", "", UUID.randomUUID(), UUID.randomUUID(),
                Map.of(), ProductStatus.ACTIVE, List.of(), List.of(), 1_000_000, 1_000_000,
                1, Instant.parse("2026-11-04T00:00:00Z")
        );
    }
}
