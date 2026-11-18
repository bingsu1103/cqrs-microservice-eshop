package com.ngogia.eshop.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.UUID;
import java.net.URI;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdWebFilterTest {

    private static final UUID GENERATED = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Test
    void preservesCanonicalUuidAndAddsItToResponse() {
        String incoming = "00000000-0000-0000-0000-000000000001";
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/")
                .header(CorrelationIdWebFilter.HEADER_NAME, incoming));
        AtomicReference<String> downstream = new AtomicReference<>();
        WebFilterChain chain = current -> {
            downstream.set(current.getRequest().getHeaders().getFirst(CorrelationIdWebFilter.HEADER_NAME));
            return Mono.empty();
        };

        new CorrelationIdWebFilter(() -> GENERATED).filter(exchange, chain).block();

        assertThat(downstream).hasValue(incoming);
        assertThat(exchange.getResponse().getHeaders().getFirst(CorrelationIdWebFilter.HEADER_NAME))
                .isEqualTo(incoming);
        assertThat((String) exchange.getAttribute(CorrelationIdWebFilter.EXCHANGE_ATTRIBUTE)).isEqualTo(incoming);
    }

    @Test
    void replacesMalformedValueInsteadOfForwardingIt() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/")
                .header(CorrelationIdWebFilter.HEADER_NAME, "not-a-uuid"));
        AtomicReference<String> downstream = new AtomicReference<>();

        new CorrelationIdWebFilter(() -> GENERATED).filter(exchange, current -> {
            downstream.set(current.getRequest().getHeaders().getFirst(CorrelationIdWebFilter.HEADER_NAME));
            return Mono.empty();
        }).block();

        assertThat(downstream).hasValue(GENERATED.toString());
    }

    @Test
    void capturesOriginalRawPathBeforeGatewayForwarding() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest
                .method(HttpMethod.GET, URI.create("/api/v1/catalog/products/a%2Fb?view=full")));

        new CorrelationIdWebFilter(() -> GENERATED).filter(exchange, current -> Mono.empty()).block();

        assertThat((String) exchange.getAttribute(CorrelationIdWebFilter.ORIGINAL_PATH_ATTRIBUTE))
                .isEqualTo("/api/v1/catalog/products/a%2Fb");
    }

    @Test
    void rejectsNonCanonicalAndAcceptsUppercaseUuid() {
        assertThat(CorrelationIdWebFilter.normalize(null)).isNull();
        assertThat(CorrelationIdWebFilter.normalize("1-1-1-1-1")).isNull();
        assertThat(CorrelationIdWebFilter.normalize("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx")).isNull();
        assertThat(CorrelationIdWebFilter.normalize("00000000-0000-0000-0000-00000000000A"))
                .isEqualTo("00000000-0000-0000-0000-00000000000a");
    }
}
