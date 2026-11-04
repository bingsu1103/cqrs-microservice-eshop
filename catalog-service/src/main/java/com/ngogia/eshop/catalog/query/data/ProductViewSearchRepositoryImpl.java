package com.ngogia.eshop.catalog.query.data;

import com.ngogia.eshop.catalog.query.model.ProductSort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class ProductViewSearchRepositoryImpl implements ProductViewSearchRepository {

    private final MongoTemplate mongoTemplate;

    public ProductViewSearchRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Page<ProductView> search(ProductSearchCriteria criteria) {
        List<Criteria> filters = new ArrayList<>();
        if (criteria.status() != null) {
            filters.add(Criteria.where("status").is(criteria.status()));
        }
        if (criteria.brandId() != null) {
            filters.add(Criteria.where("brandId").is(criteria.brandId()));
        }
        if (criteria.categoryId() != null) {
            filters.add(Criteria.where("categoryId").is(criteria.categoryId()));
        }
        if (criteria.minPrice() != null) {
            filters.add(Criteria.where("maxPrice").gte(criteria.minPrice()));
        }
        if (criteria.maxPrice() != null) {
            filters.add(Criteria.where("minPrice").lte(criteria.maxPrice()));
        }
        if (criteria.keyword() != null && !criteria.keyword().isBlank()) {
            String escaped = Pattern.quote(criteria.keyword().trim());
            filters.add(new Criteria().orOperator(
                    Criteria.where("name").regex(escaped, "i"),
                    Criteria.where("slug").regex(escaped, "i"),
                    Criteria.where("skus.code").regex(escaped, "i")
            ));
        }

        Query query = new Query();
        if (!filters.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(filters.toArray(Criteria[]::new)));
        }
        long total = mongoTemplate.count(Query.of(query).limit(-1).skip(-1), ProductView.class);
        PageRequest pageRequest = PageRequest.of(criteria.page(), criteria.size(), toSort(criteria.sort()));
        query.with(pageRequest);
        List<ProductView> items = mongoTemplate.find(query, ProductView.class);
        return new PageImpl<>(items, pageRequest, total);
    }

    private static Sort toSort(ProductSort sort) {
        return switch (sort) {
            case PRICE_ASC -> Sort.by(Sort.Direction.ASC, "minPrice", "productId");
            case PRICE_DESC -> Sort.by(Sort.Direction.DESC, "maxPrice", "productId");
            case NAME_ASC -> Sort.by(Sort.Direction.ASC, "name", "productId");
            case UPDATED_DESC -> Sort.by(Sort.Direction.DESC, "updatedAt", "productId");
        };
    }
}
