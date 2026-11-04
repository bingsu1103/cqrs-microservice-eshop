package com.ngogia.eshop.catalog.query.data;

import com.ngogia.eshop.catalog.query.model.ProductSort;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductViewSearchRepositoryImplTest {

    @ParameterizedTest
    @EnumSource(ProductSort.class)
    void buildsSafeFilteredAndPagedMongoQuery(ProductSort sort) {
        MongoTemplate template = mock(MongoTemplate.class);
        ProductView view = view();
        when(template.count(any(Query.class), eq(ProductView.class))).thenReturn(21L);
        when(template.find(any(Query.class), eq(ProductView.class))).thenReturn(List.of(view));
        ProductViewSearchRepositoryImpl repository = new ProductViewSearchRepositoryImpl(template);

        var result = repository.search(new ProductSearchCriteria(
                ProductStatus.ACTIVE,
                view.brandId(),
                view.categoryId(),
                500_000L,
                2_000_000L,
                "KB.*",
                1,
                10,
                sort
        ));

        assertThat(result.getTotalElements()).isEqualTo(21);
        assertThat(result.getContent()).containsExactly(view);
        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        verify(template).find(query.capture(), eq(ProductView.class));
        assertThat(query.getValue().getSkip()).isEqualTo(10);
        assertThat(query.getValue().getLimit()).isEqualTo(10);
        assertThat(query.getValue().getQueryObject().toString())
                .contains("ACTIVE", "brandId", "categoryId", "maxPrice", "minPrice", "\\QKB.*\\E");
    }

    private ProductView view() {
        Instant now = Instant.parse("2026-11-04T00:00:00Z");
        return new ProductView(
                UUID.randomUUID(), "Keyboard", "keyboard", "", UUID.randomUUID(), UUID.randomUUID(),
                Map.of(), ProductStatus.ACTIVE, List.of(), List.of(), 1_000_000, 1_500_000, 1, now, now
        );
    }
}
