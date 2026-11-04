package com.ngogia.eshop.catalog.query.controller;

import com.ngogia.eshop.catalog.query.model.ProductPageResponse;
import com.ngogia.eshop.catalog.query.model.ProductSort;
import com.ngogia.eshop.catalog.query.queries.ListProductsQuery;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductAdminQueryControllerTest {

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void allowsAdminToFilterNonPublicStatuses() {
        QueryGateway gateway = mock(QueryGateway.class);
        ProductPageResponse expected = new ProductPageResponse(List.of(), 0, 20, 0, 0);
        when(gateway.query(any(ListProductsQuery.class), any(ResponseType.class)))
                .thenReturn((CompletableFuture) CompletableFuture.completedFuture(expected));
        ProductAdminQueryController controller = new ProductAdminQueryController(gateway);

        ProductPageResponse actual = controller.list(
                ProductStatus.DRAFT, null, null, null, null, null, 0, 20, ProductSort.UPDATED_DESC
        );

        assertThat(actual).isEqualTo(expected);
        ArgumentCaptor<ListProductsQuery> query = ArgumentCaptor.forClass(ListProductsQuery.class);
        verify(gateway).query(query.capture(), any(ResponseType.class));
        assertThat(query.getValue().status()).isEqualTo(ProductStatus.DRAFT);
    }
}
