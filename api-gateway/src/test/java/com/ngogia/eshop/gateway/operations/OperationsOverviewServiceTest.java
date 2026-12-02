package com.ngogia.eshop.gateway.operations;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.assertj.core.api.Assertions.assertThat;

class OperationsOverviewServiceTest {
    @Test
    void resolvesDiscoveryUrisAndKeepsDirectReadinessTargets() {
        var discovered = new ConcurrentLinkedQueue<URI>();
        var direct = new ConcurrentLinkedQueue<URI>();
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> {
            direct.add(request.url());
            return Mono.just(ClientResponse.create(HttpStatus.OK).build());
        });
        var service = new OperationsOverviewService(builder, (request, next) -> {
            discovered.add(request.url());
            return Mono.just(ClientResponse.create(HttpStatus.OK).build());
        }, "lb://catalog-service", "http://localhost:8083", "http://localhost:8084",
                "http://localhost:8085", "http://localhost:8086", "http://localhost:8087");

        var response = service.overview().block(Duration.ofSeconds(2));

        assertThat(response).isNotNull();
        assertThat(response.services()).hasSize(6).allSatisfy(item -> assertThat(item.status()).isEqualTo("UP"));
        assertThat(discovered).containsExactly(URI.create("http://catalog-service/actuator/health/readiness"));
        assertThat(direct).hasSize(5).contains(URI.create("http://localhost:8083/actuator/health/readiness"));
    }

    @Test
    void aggregatesReadinessWithoutExposingActuatorPayloads() {
        WebClient client = WebClient.builder().exchangeFunction(request -> {
            HttpStatus status = request.url().getHost().equals("up") ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
            return Mono.just(ClientResponse.create(status).build());
        }).build();
        var service = new OperationsOverviewService(client, List.of(
                new OperationsOverviewService.ServiceTarget("Catalog", "http://up"),
                new OperationsOverviewService.ServiceTarget("Payment", "http://down")));

        var response = service.overview().block(Duration.ofSeconds(2));
        assertThat(response).isNotNull();
        assertThat(response.checkedAt()).isNotNull();
        assertThat(response.services()).extracting(OperationsOverviewService.ServiceHealth::status)
                .containsExactlyInAnyOrder("UP", "DOWN");
        assertThat(response.services()).allSatisfy(item -> assertThat(item.latencyMs()).isNotNegative());
    }
}
