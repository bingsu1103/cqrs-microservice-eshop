package com.ngogia.eshop.inventory.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jwt.Jwt;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InventorySecurityComponentsTest {

    @Test
    void convertsRealmRolesAndIgnoresMalformedClaims() {
        var converter = new KeycloakRealmRoleConverter();
        Jwt jwt = jwt(Map.of("sub", "subject-1", "realm_access",
                Map.of("roles", List.of("inventory-manager", "eshop-admin", 42))));
        assertThat(converter.convert(jwt).getAuthorities()).extracting("authority")
                .containsExactly("ROLE_INVENTORY_MANAGER", "ROLE_ESHOP_ADMIN");
        assertThat(converter.authorities(jwt(Map.of("sub", "subject-1", "realm_access", "bad"))))
                .isEmpty();
    }

    @Test
    void requiresConfiguredAudience() {
        var validator = new InventoryAudienceValidator("api-gateway");
        assertThat(validator.validate(jwt(Map.of("sub", "subject-1", "aud", List.of("api-gateway"))))
                .hasErrors()).isFalse();
        assertThat(validator.validate(jwt(Map.of("sub", "subject-1", "aud", List.of("other"))))
                .hasErrors()).isTrue();
        org.assertj.core.api.Assertions.assertThatIllegalArgumentException()
                .isThrownBy(() -> new InventoryAudienceValidator(" "));
    }

    @Test
    void writesSecurityProblemWithOptionalCorrelationId() throws Exception {
        var writer = new InventorySecurityErrorWriter(new ObjectMapper());
        var request = new MockHttpServletRequest("POST", "/api/v1/admin/inventory/adjustments");
        request.addHeader("X-Correlation-ID", "00000000-0000-0000-0000-000000000301");
        var response = new MockHttpServletResponse();
        writer.write(request, response, HttpStatus.FORBIDDEN, "Insufficient permission");
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).isEqualTo("application/problem+json");
        assertThat(response.getContentAsString()).contains("correlationId").contains("Insufficient permission");

        var withoutCorrelation = new MockHttpServletResponse();
        writer.write(new MockHttpServletRequest("GET", "/private"), withoutCorrelation,
                HttpStatus.UNAUTHORIZED, "Authentication required");
        assertThat(withoutCorrelation.getContentAsString()).doesNotContain("correlationId");
    }

    private Jwt jwt(Map<String, Object> claims) {
        Instant now = Instant.now();
        return new Jwt("token", now, now.plusSeconds(60), Map.of("alg", "none"), claims);
    }
}
