package com.ngogia.eshop.order.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class OrderSecurityComponentsTest {
    @Test
    void validatesAudience() {
        var validator = new OrderAudienceValidator("api-gateway");
        assertThat(validator.validate(jwt(List.of("api-gateway"))).hasErrors()).isFalse();
        assertThat(validator.validate(jwt(List.of("other"))).hasErrors()).isTrue();
        assertThatIllegalArgumentException().isThrownBy(() -> new OrderAudienceValidator(" "));
    }

    @Test
    void mapsRealmRolesAndUsesSubject() {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "none")
                .subject("customer-id").claim("realm_access", Map.of("roles", List.of("eshop-admin")))
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        var authentication = new OrderRoleConverter().convert(jwt);
        assertThat(authentication.getName()).isEqualTo("customer-id");
        assertThat(authentication.getAuthorities()).extracting("authority").contains("ROLE_ESHOP_ADMIN");
    }

    private Jwt jwt(List<String> audiences) {
        return Jwt.withTokenValue("token").header("alg", "none").subject("subject")
                .audience(audiences).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
    }
}
