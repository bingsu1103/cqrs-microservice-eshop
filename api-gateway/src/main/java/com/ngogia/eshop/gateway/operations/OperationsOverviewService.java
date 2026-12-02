package com.ngogia.eshop.gateway.operations;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.reactive.LoadBalancedExchangeFilterFunction;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class OperationsOverviewService {
    private final WebClient client;
    private final List<ServiceTarget> targets;

    @Autowired
    public OperationsOverviewService(WebClient.Builder builder, LoadBalancedExchangeFilterFunction loadBalancer,
            @Value("${eshop.gateway.catalog-uri}") String catalog,
            @Value("${eshop.gateway.inventory-uri}") String inventory,
            @Value("${eshop.gateway.cart-uri}") String cart,
            @Value("${eshop.gateway.order-uri}") String order,
            @Value("${eshop.gateway.payment-uri}") String payment,
            @Value("${eshop.gateway.notification-uri}") String notification) {
        this(builder.clone().filter((request, next) -> {
            if (!"lb".equals(request.url().getScheme())) {
                return next.exchange(request);
            }
            var serviceUri = UriComponentsBuilder.fromUri(request.url()).scheme("http").build(true).toUri();
            return loadBalancer.filter(ClientRequest.from(request).url(serviceUri).build(), next);
        }).build(), List.of(new ServiceTarget("Catalog", catalog),
                new ServiceTarget("Inventory", inventory), new ServiceTarget("Cart", cart),
                new ServiceTarget("Order", order), new ServiceTarget("Payment", payment),
                new ServiceTarget("Notification", notification)));
    }

    OperationsOverviewService(WebClient client, List<ServiceTarget> targets) {
        this.client = client;
        this.targets = List.copyOf(targets);
    }

    public Mono<OverviewResponse> overview() {
        Instant checkedAt = Instant.now();
        return Flux.fromIterable(targets).flatMap(this::check).collectList()
                .map(services -> new OverviewResponse(checkedAt, services));
    }

    private Mono<ServiceHealth> check(ServiceTarget target) {
        long started = System.nanoTime();
        return client.get().uri(target.uri() + "/actuator/health/readiness").exchangeToMono(response ->
                        Mono.just(health(target.name(), response.statusCode(), started)))
                .timeout(Duration.ofSeconds(2))
                .onErrorReturn(new ServiceHealth(target.name(), "DOWN", elapsedMillis(started)));
    }

    private ServiceHealth health(String name, HttpStatusCode status, long started) {
        return new ServiceHealth(name, status.is2xxSuccessful() ? "UP" : "DOWN", elapsedMillis(started));
    }

    private long elapsedMillis(long started) {
        return Math.max(0, Duration.ofNanos(System.nanoTime() - started).toMillis());
    }

    record ServiceTarget(String name, String uri) { }
    public record ServiceHealth(String service, String status, long latencyMs) { }
    public record OverviewResponse(Instant checkedAt, List<ServiceHealth> services) { }
}
