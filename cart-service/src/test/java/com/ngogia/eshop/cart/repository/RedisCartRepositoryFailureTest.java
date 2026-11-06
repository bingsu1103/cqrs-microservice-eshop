package com.ngogia.eshop.cart.repository;

import com.ngogia.eshop.cart.domain.CartItem;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RedisCartRepositoryFailureTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void validatesConfiguration() {
        var redis = mock(StringRedisTemplate.class);
        var mapper = new ObjectMapper();
        assertThatIllegalArgumentException().isThrownBy(() ->
                new RedisCartRepository(redis, mapper, clock, Duration.ZERO, 1));
        assertThatIllegalArgumentException().isThrownBy(() ->
                new RedisCartRepository(redis, mapper, clock, Duration.ofMinutes(1), 0));
    }

    @SuppressWarnings("unchecked")
    @Test
    void failsAfterCompareAndSetRetryBudget() {
        var redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.get(any())).thenReturn(null);
        when(redis.execute(any(org.springframework.data.redis.core.script.RedisScript.class),
                anyList(), any(), any(), any())).thenReturn(0L);
        var repository = new RedisCartRepository(redis, new ObjectMapper(), clock, Duration.ofMinutes(1), 1);

        assertThatThrownBy(() -> repository.mutate("owner", cart -> cart.put(item(), 50, 99)))
                .isInstanceOf(CartConcurrentModification.class);
    }

    @SuppressWarnings("unchecked")
    @Test
    void rejectsCorruptOrMismatchedStoredCart() throws Exception {
        var redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        var repository = new RedisCartRepository(redis, new ObjectMapper(), clock, Duration.ofMinutes(1), 1);

        when(values.get(any())).thenReturn("not-json");
        assertThatThrownBy(() -> repository.find("owner")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("deserialize");

        String otherOwner = new ObjectMapper().writeValueAsString(
                com.ngogia.eshop.cart.domain.Cart.empty("other", clock.instant(), clock.instant().plusSeconds(60)));
        when(values.get(any())).thenReturn(otherOwner);
        assertThatThrownBy(() -> repository.find("owner")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("owner");
    }

    private CartItem item() {
        return new CartItem(UUID.randomUUID(), UUID.randomUUID(), "Mouse", "M-1", Map.of(),
                1, "VND", null, 1, 1);
    }
}
