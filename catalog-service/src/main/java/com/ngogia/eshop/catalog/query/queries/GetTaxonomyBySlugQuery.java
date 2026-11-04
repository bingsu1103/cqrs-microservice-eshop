package com.ngogia.eshop.catalog.query.queries;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;

public record GetTaxonomyBySlugQuery(TaxonomyType type, String slug, ProductStatus requiredStatus) {
}
