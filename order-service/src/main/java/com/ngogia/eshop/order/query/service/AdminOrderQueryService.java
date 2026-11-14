package com.ngogia.eshop.order.query.service;

import com.ngogia.eshop.order.command.controller.OrderNotFound;
import com.ngogia.eshop.order.query.data.OrderView;
import com.ngogia.eshop.order.query.model.OrderPageResponse;
import com.ngogia.eshop.order.query.model.OrderResponse;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AdminOrderQueryService {
    private final MongoTemplate mongo;

    public AdminOrderQueryService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public OrderPageResponse list(OrderStatus status, String search, Instant createdFrom, Instant createdTo,
                                  int page, int size) {
        List<Criteria> filters = new ArrayList<>();
        if (status != null) filters.add(Criteria.where("status").is(status));
        if (createdFrom != null || createdTo != null) {
            Criteria createdAt = Criteria.where("createdAt");
            if (createdFrom != null) createdAt = createdAt.gte(createdFrom);
            if (createdTo != null) createdAt = createdAt.lte(createdTo);
            filters.add(createdAt);
        }
        if (search != null && !search.isBlank()) {
            String value = search.trim();
            List<Criteria> matches = new ArrayList<>(List.of(
                    Criteria.where("orderNumber").regex(Pattern.compile(Pattern.quote(value), Pattern.CASE_INSENSITIVE)),
                    Criteria.where("paymentReference").regex(Pattern.compile(Pattern.quote(value), Pattern.CASE_INSENSITIVE)),
                    Criteria.where("customerId").regex(Pattern.compile(Pattern.quote(value), Pattern.CASE_INSENSITIVE))));
            try {
                matches.add(Criteria.where("orderId").is(UUID.fromString(value)));
            } catch (IllegalArgumentException ignored) {
                // A normal text search is expected more often than a UUID.
            }
            filters.add(new Criteria().orOperator(matches));
        }

        Query query = new Query();
        if (!filters.isEmpty()) query.addCriteria(new Criteria().andOperator(filters));
        long total = mongo.count(query, OrderView.class);
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        List<OrderView> content = mongo.find(query.with(pageable), OrderView.class);
        return OrderPageResponse.from(new PageImpl<>(content, pageable, total));
    }

    public OrderResponse get(UUID orderId) {
        OrderView view = mongo.findById(orderId, OrderView.class);
        if (view == null) throw new OrderNotFound(orderId);
        return OrderResponse.from(view);
    }
}
