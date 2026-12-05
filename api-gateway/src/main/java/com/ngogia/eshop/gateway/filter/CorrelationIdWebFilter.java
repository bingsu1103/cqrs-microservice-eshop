package com.ngogia.eshop.gateway.filter;

import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.UUID;
import java.util.function.Supplier;

@Component
public final class CorrelationIdWebFilter implements WebFilter, Ordered {

    public static final String HEADER_NAME = "X-Correlation-ID";
    public static final String EXCHANGE_ATTRIBUTE = CorrelationIdWebFilter.class.getName() + ".value";
    public static final String ORIGINAL_PATH_ATTRIBUTE = CorrelationIdWebFilter.class.getName() + ".originalPath";

    private final Supplier<UUID> uuidSupplier;

    public CorrelationIdWebFilter() {
        this(UUID::randomUUID);
    }

    CorrelationIdWebFilter(Supplier<UUID> uuidSupplier) {
        this.uuidSupplier = uuidSupplier;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String incoming = normalize(exchange.getRequest().getHeaders().getFirst(HEADER_NAME));
        String correlationId = incoming == null ? uuidSupplier.get().toString() : incoming;
        exchange.getAttributes().put(EXCHANGE_ATTRIBUTE, correlationId);
        exchange.getAttributes().put(ORIGINAL_PATH_ATTRIBUTE, exchange.getRequest().getURI().getRawPath());
        exchange.getResponse().getHeaders().set(HEADER_NAME, correlationId);
        ServerWebExchange mutated = exchange.mutate().request(request ->
                request.headers(headers -> headers.set(HEADER_NAME, correlationId))).build();
        return chain.filter(mutated);
    }

    static String normalize(String candidate) {
        if (candidate == null || candidate.length() != 36) return null;
        try {
            UUID parsed = UUID.fromString(candidate);
            return parsed.toString().equalsIgnoreCase(candidate) ? parsed.toString() : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
