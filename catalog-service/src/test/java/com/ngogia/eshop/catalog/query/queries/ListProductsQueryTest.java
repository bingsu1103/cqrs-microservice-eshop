package com.ngogia.eshop.catalog.query.queries;

import com.ngogia.eshop.catalog.query.model.ProductSort;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ListProductsQueryTest {
    @Test
    void defaultsSortAndAcceptsOpenPriceBounds() {
        var query = query(null, null, null, 0, 20, null);
        assertThat(query.sort()).isEqualTo(ProductSort.UPDATED_DESC);
    }

    @Test
    void rejectsInvalidFiltersAndPagination() {
        assertThatThrownBy(() -> query(-1L, null, null, 0, 20, ProductSort.NAME_ASC))
                .hasMessage("Price filters must not be negative");
        assertThatThrownBy(() -> query(null, -1L, null, 0, 20, ProductSort.NAME_ASC))
                .hasMessage("Price filters must not be negative");
        assertThatThrownBy(() -> query(20L, 10L, null, 0, 20, ProductSort.NAME_ASC))
                .hasMessage("Minimum price must not exceed maximum price");
        assertThatThrownBy(() -> query(null, null, null, -1, 20, ProductSort.NAME_ASC))
                .hasMessage("Invalid catalog page request");
        assertThatThrownBy(() -> query(null, null, null, 0, 0, ProductSort.NAME_ASC))
                .hasMessage("Invalid catalog page request");
        assertThatThrownBy(() -> query(null, null, null, 0, 101, ProductSort.NAME_ASC))
                .hasMessage("Invalid catalog page request");
        assertThatThrownBy(() -> query(null, null, "x".repeat(101), 0, 20, ProductSort.NAME_ASC))
                .hasMessage("Search keyword is too long");
    }

    private ListProductsQuery query(
            Long minPrice, Long maxPrice, String keyword, int page, int size, ProductSort sort
    ) {
        return new ListProductsQuery(null, null, null, minPrice, maxPrice, keyword, page, size, sort);
    }
}
