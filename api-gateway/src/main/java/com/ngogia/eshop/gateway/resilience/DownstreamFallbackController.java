package com.ngogia.eshop.gateway.resilience;

import com.ngogia.eshop.gateway.filter.CorrelationIdWebFilter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.Set;

import static org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_ORIGINAL_REQUEST_URL_ATTR;

@RestController
public class DownstreamFallbackController {

    @RequestMapping("/internal/downstream-unavailable")
    public Mono<ResponseEntity<ProblemDetail>> unavailable(ServerWebExchange exchange) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The requested service is temporarily unavailable. Retry later.");
        problem.setTitle("Downstream service unavailable");
        problem.setInstance(originalRequestPath(exchange));
        String correlationId = exchange.getAttribute(CorrelationIdWebFilter.EXCHANGE_ATTRIBUTE);
        if (correlationId != null && !correlationId.isBlank()) {
            problem.setProperty("correlationId", correlationId);
        }
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem));
    }

    private URI originalRequestPath(ServerWebExchange exchange) {
        String capturedPath = exchange.getAttribute(CorrelationIdWebFilter.ORIGINAL_PATH_ATTRIBUTE);
        if (capturedPath != null && !capturedPath.isBlank()) {
            return URI.create(capturedPath);
        }
        Set<URI> originalUrls = exchange.getAttribute(GATEWAY_ORIGINAL_REQUEST_URL_ATTR);
        if (originalUrls != null && !originalUrls.isEmpty()) {
            URI original = originalUrls.iterator().next();
            return URI.create(original.getPath());
        }
        return URI.create(exchange.getRequest().getPath().value());
    }
}
