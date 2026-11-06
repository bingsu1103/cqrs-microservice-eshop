package com.ngogia.eshop.cart.repository;

import com.ngogia.eshop.cart.domain.CartItem;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class RedisCartRepositoryIntegrationTest {
    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:7.4-alpine"))
            .withExposedPorts(6379);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redis;
    private static RedisCartRepository repository;

    @BeforeAll
    static void setUp() {
        connectionFactory = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(6379));
        connectionFactory.afterPropertiesSet();
        connectionFactory.start();
        redis = new StringRedisTemplate(connectionFactory);
        redis.afterPropertiesSet();
        repository = new RedisCartRepository(redis, new ObjectMapper(),
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC),
                Duration.ofMinutes(30), 100);
    }

    @AfterAll
    static void tearDown() {
        if (connectionFactory != null) connectionFactory.destroy();
    }

    @BeforeEach
    void clearRedis() {
        var keys = redis.keys("eshop:cart:v1:*");
        if (!keys.isEmpty()) redis.delete(keys);
    }

    @Test
    void persistsWithTtlAndHashesOwnerInRedisKey() {
        String owner = "sensitive-keycloak-subject";
        repository.mutate(owner, cart -> cart.put(item(1), 50, 99));

        var loaded = repository.find(owner);
        assertThat(loaded.totalQuantity()).isEqualTo(1);
        assertThat(loaded.version()).isEqualTo(1);

        var keys = redis.keys("eshop:cart:v1:*");
        assertThat(keys).hasSize(1);
        String storedKey = keys.iterator().next();
        assertThat(storedKey).doesNotContain(owner);
        assertThat(redis.getExpire(storedKey)).isBetween(29L * 60, 30L * 60);

        repository.delete(owner);
        assertThat(repository.find(owner).items()).isEmpty();
    }

    @Test
    void compareAndSetPreservesAllConcurrentMutations() throws Exception {
        String owner = "concurrent-owner";
        int requests = 20;
        try (var executor = Executors.newFixedThreadPool(requests)) {
            var futures = new ArrayList<java.util.concurrent.Future<?>>();
            for (int index = 0; index < requests; index++) {
                futures.add(executor.submit(() -> repository.mutate(owner,
                        cart -> cart.put(item(1), 50, 99))));
            }
            for (var future : futures) future.get();
        }

        var loaded = repository.find(owner);
        assertThat(loaded.totalQuantity()).isEqualTo(requests);
        assertThat(loaded.version()).isEqualTo(requests);
    }

    private static CartItem item(int quantity) {
        return new CartItem(UUID.fromString("00000000-0000-0000-0000-000000000101"),
                UUID.fromString("00000000-0000-0000-0000-000000000102"),
                "Mouse", "MOUSE-1", Map.of(), 100_000, "VND", null, quantity, 1);
    }
}
