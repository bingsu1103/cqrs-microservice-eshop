package com.ngogia.eshop.gateway.resilience;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlMapFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GatewayCircuitBreakerConfigurationTest {

    @Test
    @SuppressWarnings("unchecked")
    void circuitBreakerStatusCodesAreConfiguredAsYamlLists() {
        var yaml = new YamlMapFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        Map<String, Object> root = yaml.getObject();

        Map<String, Object> spring = (Map<String, Object>) root.get("spring");
        Map<String, Object> cloud = (Map<String, Object>) spring.get("cloud");
        Map<String, Object> gateway = (Map<String, Object>) cloud.get("gateway");
        Map<String, Object> server = (Map<String, Object>) gateway.get("server");
        Map<String, Object> webflux = (Map<String, Object>) server.get("webflux");
        List<Map<String, Object>> routes = (List<Map<String, Object>>) webflux.get("routes");

        var circuitBreakerFilters = routes.stream()
                .flatMap(route -> ((List<Object>) route.get("filters")).stream())
                .filter(Map.class::isInstance)
                .map(filter -> (Map<String, Object>) filter)
                .filter(filter -> "CircuitBreaker".equals(filter.get("name")))
                .toList();

        assertThat(circuitBreakerFilters).isNotEmpty();
        assertThat(circuitBreakerFilters)
                .allSatisfy(filter -> {
                    Map<String, Object> args = (Map<String, Object>) filter.get("args");
                    assertThat(args.get("statusCodes"))
                            .isEqualTo(List.of(500, 501, 502, 503, 504, 505, 506, 507, 508, 510, 511));
                });
    }

    @Test
    @SuppressWarnings("unchecked")
    void disablesDefaultOneSecondTimeLimiterInFavorOfGatewayHttpTimeout() {
        var yaml = new YamlMapFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        Map<String, Object> root = yaml.getObject();
        Map<String, Object> spring = (Map<String, Object>) root.get("spring");
        Map<String, Object> cloud = (Map<String, Object>) spring.get("cloud");
        Map<String, Object> circuitbreaker = (Map<String, Object>) cloud.get("circuitbreaker");
        Map<String, Object> resilience4j = (Map<String, Object>) circuitbreaker.get("resilience4j");
        Map<String, Object> gateway = (Map<String, Object>) cloud.get("gateway");
        Map<String, Object> server = (Map<String, Object>) gateway.get("server");
        Map<String, Object> webflux = (Map<String, Object>) server.get("webflux");
        Map<String, Object> httpclient = (Map<String, Object>) webflux.get("httpclient");

        assertThat(resilience4j.get("disable-time-limiter")).isEqualTo(true);
        assertThat(httpclient.get("response-timeout")).isEqualTo("10s");
    }
}
