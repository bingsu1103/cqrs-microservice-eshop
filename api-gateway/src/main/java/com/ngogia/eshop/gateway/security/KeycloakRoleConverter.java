package com.ngogia.eshop.gateway.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;

public final class KeycloakRoleConverter implements Converter<Jwt, Mono<AbstractAuthenticationToken>> {

    private final JwtGrantedAuthoritiesConverter scopeConverter = new JwtGrantedAuthoritiesConverter();

    @Override
    public Mono<AbstractAuthenticationToken> convert(Jwt jwt) {
        Collection<GrantedAuthority> authorities = new LinkedHashSet<>(scopeAuthorities(jwt));
        authorities.addAll(realmRoleAuthorities(jwt));
        return Mono.just(new JwtAuthenticationToken(jwt, authorities, principalName(jwt)));
    }

    private Collection<GrantedAuthority> scopeAuthorities(Jwt jwt) {
        Collection<GrantedAuthority> authorities = scopeConverter.convert(jwt);
        return authorities == null ? java.util.List.of() : authorities;
    }

    private Collection<GrantedAuthority> realmRoleAuthorities(Jwt jwt) {
        Collection<GrantedAuthority> authorities = new ArrayList<>();
        Object realmAccess = jwt.getClaim("realm_access");
        if (realmAccess instanceof Map<?, ?> realmMap && realmMap.get("roles") instanceof Collection<?> roles) {
            roles.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .map(KeycloakRoleConverter::roleAuthority)
                    .forEach(authorities::add);
        }
        return authorities;
    }

    private String principalName(Jwt jwt) {
        String username = jwt.getClaimAsString("preferred_username");
        return username == null || username.isBlank() ? jwt.getSubject() : username;
    }

    private static GrantedAuthority roleAuthority(String role) {
        return new SimpleGrantedAuthority("ROLE_" + role.replace('-', '_').toUpperCase(Locale.ROOT));
    }
}
