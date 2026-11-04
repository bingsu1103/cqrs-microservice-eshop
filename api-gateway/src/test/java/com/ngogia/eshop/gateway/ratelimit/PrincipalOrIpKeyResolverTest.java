package com.ngogia.eshop.gateway.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.context.SecurityContextServerWebExchange;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PrincipalOrIpKeyResolverTest {

    private final PrincipalOrIpKeyResolver resolver = new PrincipalOrIpKeyResolver();

    @Test
    void usesStableJwtSubjectForAuthenticatedRequests() {
        Instant now = Instant.now();
        Jwt jwt = new Jwt("token", now, now.plusSeconds(60), Map.of("alg", "none"),
                Map.of("sub", "user-123", "preferred_username", "mutable-name"));
        var exchange = new SecurityContextServerWebExchange(
                MockServerWebExchange.from(MockServerHttpRequest.get("/")),
                reactor.core.publisher.Mono.just(new SecurityContextImpl(new JwtAuthenticationToken(jwt))));

        assertThat(resolver.resolve(exchange).block()).isEqualTo("subject:user-123");
    }

    @Test
    void fallsBackToRemoteIpForAnonymousRequests() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/")
                .remoteAddress(new InetSocketAddress("192.0.2.10", 32100)));
        assertThat(resolver.resolve(exchange).block()).isEqualTo("ip:192.0.2.10");
    }

    @Test
    void supportsNonJwtAuthenticatedPrincipals() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "service-client", "ignored", java.util.List.of());
        var exchange = new SecurityContextServerWebExchange(
                MockServerWebExchange.from(MockServerHttpRequest.get("/")),
                reactor.core.publisher.Mono.just(new SecurityContextImpl(authentication)));
        assertThat(resolver.resolve(exchange).block()).isEqualTo("principal:service-client");
    }

    @Test
    void providesNonEmptyFailClosedKeyWhenRemoteAddressIsUnavailable() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/"));
        assertThat(resolver.resolve(exchange).block()).isEqualTo("ip:unknown");

        var unresolved = MockServerWebExchange.from(MockServerHttpRequest.get("/")
                .remoteAddress(InetSocketAddress.createUnresolved("unknown.invalid", 1234)));
        assertThat(resolver.resolve(unresolved).block()).isEqualTo("ip:unknown");
    }
}
