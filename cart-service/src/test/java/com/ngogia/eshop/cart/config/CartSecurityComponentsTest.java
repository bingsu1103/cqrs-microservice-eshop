package com.ngogia.eshop.cart.config;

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
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class CartSecurityComponentsTest {
    @Test
    void convertsRealmRolesAndUsesSubjectAsPrincipalName() {
        Jwt jwt = jwt(Map.of("sub", "subject-1", "realm_access",
                Map.of("roles", List.of("customer", "eshop-admin", 42))));
        var authentication = new KeycloakRealmRoleConverter().convert(jwt);
        assertThat(authentication.getName()).isEqualTo("subject-1");
        assertThat(authentication.getAuthorities()).extracting("authority")
                .containsExactly("ROLE_CUSTOMER", "ROLE_ESHOP_ADMIN");
        assertThat(new KeycloakRealmRoleConverter().convert(
                jwt(Map.of("sub", "subject-2", "realm_access", "bad"))).getAuthorities()).isEmpty();
    }

    @Test
    void validatesRequiredAudience() {
        var validator = new CartAudienceValidator("api-gateway");
        assertThat(validator.validate(jwt(Map.of("sub", "a", "aud", List.of("api-gateway")))).hasErrors())
                .isFalse();
        assertThat(validator.validate(jwt(Map.of("sub", "a", "aud", List.of("other")))).hasErrors())
                .isTrue();
        assertThatIllegalArgumentException().isThrownBy(() -> new CartAudienceValidator(" "));
    }

    @Test
    void writesProblemDetailsWithCorrelationId() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/v1/cart");
        request.addHeader("X-Correlation-ID", "00000000-0000-0000-0000-000000000201");
        var response = new MockHttpServletResponse();
        new CartSecurityErrorWriter(new ObjectMapper()).write(
                request, response, HttpStatus.UNAUTHORIZED, "Authentication required");
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).isEqualTo("application/problem+json");
        assertThat(response.getContentAsString()).contains("correlationId").contains("Authentication required");
    }

    private Jwt jwt(Map<String, Object> claims) {
        Instant now = Instant.now();
        return new Jwt("token", now, now.plusSeconds(60), Map.of("alg", "none"), claims);
    }
}
