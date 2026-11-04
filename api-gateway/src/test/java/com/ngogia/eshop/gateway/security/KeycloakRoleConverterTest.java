package com.ngogia.eshop.gateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakRoleConverterTest {

    private final KeycloakRoleConverter converter = new KeycloakRoleConverter();

    @Test
    void mapsRealmRolesScopesAndUsername() {
        Jwt jwt = jwt(Map.of(
                "sub", "user-1",
                "preferred_username", "an",
                "scope", "openid catalog.read",
                "realm_access", Map.of("roles", List.of("catalog-manager", "eshop-admin"))));

        var authentication = converter.convert(jwt).block();

        assertThat(authentication).isNotNull();
        assertThat(authentication.getName()).isEqualTo("an");
        assertThat(authentication.getAuthorities()).extracting("authority")
                .contains("SCOPE_openid", "SCOPE_catalog.read", "ROLE_CATALOG_MANAGER", "ROLE_ESHOP_ADMIN");
    }

    @Test
    void fallsBackToSubjectAndIgnoresMalformedRoles() {
        Jwt jwt = jwt(Map.of("sub", "user-1", "realm_access", "invalid"));
        var authentication = converter.convert(jwt).block();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getName()).isEqualTo("user-1");
        assertThat(authentication.getAuthorities()).isEmpty();
    }

    @Test
    void ignoresNonStringRolesAndBlankUsername() {
        Jwt jwt = jwt(Map.of(
                "sub", "user-1",
                "preferred_username", " ",
                "realm_access", Map.of("roles", List.of("customer", 42))));
        var authentication = converter.convert(jwt).block();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getName()).isEqualTo("user-1");
        assertThat(authentication.getAuthorities()).extracting("authority").containsExactly("ROLE_CUSTOMER");
    }

    @Test
    void handlesRealmMapWithoutRoles() {
        var authentication = converter.convert(jwt(Map.of(
                "sub", "user-1", "realm_access", Map.of("other", "value")))).block();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getAuthorities()).isEmpty();
    }

    private Jwt jwt(Map<String, Object> claims) {
        Instant now = Instant.now();
        return new Jwt("token", now, now.plusSeconds(60), Map.of("alg", "none"), claims);
    }
}
