package com.ngogia.eshop.notification.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationSecurityComponentsTest {
    @Test
    void validatesAudienceAndConvertsRealmRoles() {
        Jwt jwt = new Jwt("token", Instant.now(), Instant.now().plusSeconds(60), Map.of("alg", "none"),
                Map.of("sub", "admin", "aud", List.of("api-gateway"),
                        "realm_access", Map.of("roles", List.of("eshop-admin"))));
        assertThat(new NotificationAudienceValidator("api-gateway").validate(jwt).hasErrors()).isFalse();
        assertThat(new NotificationRoleConverter().convert(jwt).getAuthorities())
                .extracting(Object::toString).contains("ROLE_ESHOP_ADMIN");
    }
}
