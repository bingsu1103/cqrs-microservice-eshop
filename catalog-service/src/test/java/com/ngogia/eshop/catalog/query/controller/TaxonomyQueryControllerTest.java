package com.ngogia.eshop.catalog.query.controller;

import com.ngogia.eshop.catalog.query.model.TaxonomyResponse;
import com.ngogia.eshop.catalog.query.queries.GetTaxonomyBySlugQuery;
import com.ngogia.eshop.catalog.query.queries.ListTaxonomiesQuery;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TaxonomyQueryControllerTest {
    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void publicQueriesOnlyReturnActiveTaxonomies() {
        QueryGateway gateway = mock(QueryGateway.class);
        TaxonomyResponse response = new TaxonomyResponse(
                UUID.randomUUID(), TaxonomyType.BRAND, "Logitech", "logitech",
                ProductStatus.ACTIVE, Instant.parse("2026-11-04T09:00:00Z")
        );
        when(gateway.query(isA(ListTaxonomiesQuery.class), any(ResponseType.class)))
                .thenAnswer(invocation -> {
                    ListTaxonomiesQuery query = invocation.getArgument(0);
                    assertThat(query.requiredStatus()).isEqualTo(ProductStatus.ACTIVE);
                    return CompletableFuture.completedFuture(List.of(response));
                });
        when(gateway.query(isA(GetTaxonomyBySlugQuery.class), any(ResponseType.class)))
                .thenReturn((CompletableFuture) CompletableFuture.completedFuture(Optional.of(response)));
        TaxonomyQueryController controller = new TaxonomyQueryController(gateway);

        assertThat(controller.brands()).containsExactly(response);
        assertThat(controller.brand("logitech")).isEqualTo(response);
    }
}
