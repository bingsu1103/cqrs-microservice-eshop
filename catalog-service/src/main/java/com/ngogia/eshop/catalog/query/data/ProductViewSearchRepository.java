package com.ngogia.eshop.catalog.query.data;

import org.springframework.data.domain.Page;

public interface ProductViewSearchRepository {

    Page<ProductView> search(ProductSearchCriteria criteria);
}
