package com.ngogia.eshop.gateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class GatewayAudienceValidatorTest {

    @Test
    void acceptsRequiredAudience() {
        GatewayAudienceValidator validator = new GatewayAudienceValidator("api-gateway");
        assertThat(validator.validate(jwt(List.of("account", "api-gateway"))).hasErrors()).isFalse();
    }

    @Test
    void rejectsMissingAudience() {
        GatewayAudienceValidator validator = new GatewayAudienceValidator("api-gateway");
        assertThat(validator.validate(jwt(List.of("account"))).hasErrors()).isTrue();
    }

    @Test
    void rejectsBlankConfiguration() {
        assertThatIllegalArgumentException().isThrownBy(() -> new GatewayAudienceValidator(" "));
        assertThatIllegalArgumentException().isThrownBy(() -> new GatewayAudienceValidator(null));
    }

    private Jwt jwt(List<String> audiences) {
        Instant now = Instant.now();
        return new Jwt("token", now, now.plusSeconds(60),
                java.util.Map.of("alg", "none"),
                java.util.Map.of("sub", "user-1", "aud", audiences));
    }
}
