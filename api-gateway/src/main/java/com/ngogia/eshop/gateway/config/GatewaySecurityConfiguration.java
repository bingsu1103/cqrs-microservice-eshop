package com.ngogia.eshop.gateway.config;

import tools.jackson.databind.ObjectMapper;
import com.ngogia.eshop.gateway.security.GatewayAudienceValidator;
import com.ngogia.eshop.gateway.security.KeycloakRoleConverter;
import com.ngogia.eshop.gateway.security.SecurityProblemWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.security.web.server.header.XFrameOptionsServerHttpHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class GatewaySecurityConfiguration {

    @Bean
    SecurityWebFilterChain gatewaySecurityWebFilterChain(
            ServerHttpSecurity http,
            KeycloakRoleConverter roleConverter,
            SecurityProblemWriter problemWriter
    ) {
        return http
                .cors(Customizer.withDefaults())
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .authorizeExchange(authorize -> authorize
                        .pathMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/v1/catalog/**").permitAll()
                        .pathMatchers(HttpMethod.HEAD, "/api/v1/catalog/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/v1/inventory/skus/*/availability").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/v1/payments/vnpay/ipn").permitAll()
                        .pathMatchers("/api/v1/cart", "/api/v1/cart/**").authenticated()
                        .pathMatchers("/api/v1/orders", "/api/v1/orders/**").authenticated()
                        .pathMatchers("/api/v1/admin/inventory/**")
                        .hasAnyRole("INVENTORY_MANAGER", "ESHOP_ADMIN")
                        .pathMatchers("/api/v1/admin/payments/**")
                        .hasAnyRole("ORDER_MANAGER", "ESHOP_ADMIN")
                        .pathMatchers("/api/v1/admin/orders/**")
                        .hasAnyRole("ORDER_MANAGER", "ESHOP_ADMIN")
                        .pathMatchers("/api/v1/inventory/reservations/**")
                        .hasAnyRole("ORDER_MANAGER", "ESHOP_ADMIN")
                        .pathMatchers(HttpMethod.GET, "/api/v1/admin/catalog/products")
                        .hasAnyRole("CATALOG_MANAGER", "INVENTORY_MANAGER", "ESHOP_ADMIN")
                        .pathMatchers("/api/v1/admin/products/**", "/api/v1/admin/brands/**",
                                "/api/v1/admin/categories/**", "/api/v1/admin/catalog/**")
                        .hasAnyRole("CATALOG_MANAGER", "ESHOP_ADMIN")
                        .pathMatchers("/api/v1/admin/**").hasRole("ESHOP_ADMIN")
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(roleConverter))
                        .authenticationEntryPoint((exchange, ignored) -> problemWriter.write(
                                exchange, HttpStatus.UNAUTHORIZED, "Authentication required")))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((exchange, ignored) -> problemWriter.write(
                                exchange, HttpStatus.UNAUTHORIZED, "Authentication required"))
                        .accessDeniedHandler((exchange, ignored) -> problemWriter.write(
                                exchange, HttpStatus.FORBIDDEN, "Insufficient permission")))
                .headers(headers -> headers
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(frame -> frame.mode(XFrameOptionsServerHttpHeadersWriter.Mode.DENY)))
                .build();
    }

    @Bean
    ReactiveJwtDecoder gatewayJwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwkSetUri,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer,
            @Value("${eshop.gateway.required-audience}") String audience
    ) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                new GatewayAudienceValidator(audience)));
        return decoder;
    }

    @Bean
    KeycloakRoleConverter keycloakRoleConverter() {
        return new KeycloakRoleConverter();
    }

    @Bean
    SecurityProblemWriter securityProblemWriter(ObjectMapper objectMapper) {
        return new SecurityProblemWriter(objectMapper);
    }

    @Bean
    CorsConfigurationSource gatewayCorsConfigurationSource(
            @Value("${eshop.gateway.allowed-origins}") List<String> allowedOrigins
    ) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of(
                "Authorization", "Content-Type", "Idempotency-Key", "If-None-Match", "X-Correlation-ID"));
        configuration.setExposedHeaders(List.of(
                "ETag", "Location", "Retry-After", "X-Correlation-ID", "X-RateLimit-Remaining"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
