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

@RestController
public class DownstreamFallbackController {

    @RequestMapping("/internal/downstream-unavailable")
    public Mono<ResponseEntity<ProblemDetail>> unavailable(ServerWebExchange exchange) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The requested service is temporarily unavailable. Retry later.");
        problem.setTitle("Downstream service unavailable");
        problem.setInstance(URI.create(exchange.getRequest().getPath().value()));
        String correlationId = exchange.getAttribute(CorrelationIdWebFilter.EXCHANGE_ATTRIBUTE);
        if (correlationId != null && !correlationId.isBlank()) {
            problem.setProperty("correlationId", correlationId);
        }
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem));
    }
}
