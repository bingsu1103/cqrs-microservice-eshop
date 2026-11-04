package com.ngogia.eshop.gateway.ratelimit;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.security.Principal;

public final class PrincipalOrIpKeyResolver implements KeyResolver {

    @Override
    public Mono<String> resolve(ServerWebExchange exchange) {
        return exchange.getPrincipal()
                .map(this::principalKey)
                .switchIfEmpty(Mono.fromSupplier(() -> remoteAddressKey(exchange)));
    }

    private String principalKey(Principal principal) {
        if (principal instanceof JwtAuthenticationToken jwtAuthentication) {
            return "subject:" + jwtAuthentication.getToken().getSubject();
        }
        return "principal:" + principal.getName();
    }

    private String remoteAddressKey(ServerWebExchange exchange) {
        InetSocketAddress remoteAddress = exchange.getRequest().getRemoteAddress();
        if (remoteAddress == null || remoteAddress.getAddress() == null) return "ip:unknown";
        return "ip:" + remoteAddress.getAddress().getHostAddress();
    }
}
