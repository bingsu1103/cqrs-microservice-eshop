package com.ngogia.eshop.gateway.security;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SecurityProblemWriter {

    private final ObjectMapper objectMapper;

    public SecurityProblemWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Mono<Void> write(ServerWebExchange exchange, HttpStatus status, String title) {
        if (exchange.getResponse().isCommitted()) return Mono.empty();
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("type", "about:blank");
        problem.put("title", title);
        problem.put("status", status.value());
        problem.put("instance", exchange.getRequest().getPath().value());
        String correlationId = exchange.getRequest().getHeaders().getFirst("X-Correlation-ID");
        if (correlationId != null) problem.put("correlationId", correlationId);
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(json(problem));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    private byte[] json(Map<String, Object> problem) {
        try {
            return objectMapper.writeValueAsBytes(problem);
        } catch (JacksonException exception) {
            return "{\"title\":\"Security error\",\"status\":500}"
                    .getBytes(StandardCharsets.UTF_8);
        }
    }
}
