package com.ngogia.eshop.order.query.model;

import org.springframework.data.domain.Page;

import java.util.List;

public record OrderPageResponse(
        List<OrderResponse> content, int page, int size, long totalElements, int totalPages) {
    public static OrderPageResponse from(Page<com.ngogia.eshop.order.query.data.OrderView> source) {
        return new OrderPageResponse(source.getContent().stream().map(OrderResponse::from).toList(),
                source.getNumber(), source.getSize(), source.getTotalElements(), source.getTotalPages());
    }
}
