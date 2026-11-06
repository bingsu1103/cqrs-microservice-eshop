package com.ngogia.eshop.cart.repository;

import com.ngogia.eshop.cart.domain.Cart;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.function.UnaryOperator;

@Repository
public class RedisCartRepository implements CartRepository {

    private static final String ABSENT = "__ESHOP_CART_ABSENT__";
    private static final DefaultRedisScript<Long> COMPARE_AND_SET = new DefaultRedisScript<>("""
            local current = redis.call('GET', KEYS[1])
            if ARGV[1] == '__ESHOP_CART_ABSENT__' then
              if current then return 0 end
            elseif current ~= ARGV[1] then
              return 0
            end
            redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[3])
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final Duration ttl;
    private final int mutationRetries;

    public RedisCartRepository(StringRedisTemplate redis,
                               ObjectMapper objectMapper,
                               Clock clock,
                               @Value("${eshop.cart.ttl}") Duration ttl,
                               @Value("${eshop.cart.mutation-retries}") int mutationRetries) {
        if (ttl.isZero() || ttl.isNegative()) throw new IllegalArgumentException("Cart TTL must be positive");
        if (mutationRetries < 1) throw new IllegalArgumentException("Cart mutation retries must be positive");
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.ttl = ttl;
        this.mutationRetries = mutationRetries;
    }

    @Override
    public Cart find(String ownerId) {
        String raw = redis.opsForValue().get(key(ownerId));
        return raw == null ? empty(ownerId) : decodeAndVerify(raw, ownerId);
    }

    @Override
    public Cart mutate(String ownerId, UnaryOperator<Cart> mutation) {
        String key = key(ownerId);
        for (int attempt = 0; attempt < mutationRetries; attempt++) {
            String currentRaw = redis.opsForValue().get(key);
            Cart current = currentRaw == null ? empty(ownerId) : decodeAndVerify(currentRaw, ownerId);
            Instant now = clock.instant();
            Cart changed = mutation.apply(current).persisted(now, now.plus(ttl));
            String changedRaw = encode(changed);
            Long result = redis.execute(COMPARE_AND_SET, List.of(key),
                    currentRaw == null ? ABSENT : currentRaw, changedRaw, Long.toString(ttl.toMillis()));
            if (Long.valueOf(1).equals(result)) return changed;
        }
        throw new CartConcurrentModification();
    }

    @Override
    public void delete(String ownerId) {
        redis.delete(key(ownerId));
    }

    private Cart empty(String ownerId) {
        Instant now = clock.instant();
        return Cart.empty(ownerId, now, now.plus(ttl));
    }

    private Cart decodeAndVerify(String raw, String expectedOwner) {
        try {
            Cart cart = objectMapper.readValue(raw, Cart.class);
            if (!cart.ownerId().equals(expectedOwner)) {
                throw new IllegalStateException("Stored cart owner does not match Redis key owner");
            }
            return cart;
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot deserialize cart", exception);
        }
    }

    private String encode(Cart cart) {
        try {
            return objectMapper.writeValueAsString(cart);
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot serialize cart", exception);
        }
    }

    private String key(String ownerId) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(ownerId.getBytes(StandardCharsets.UTF_8));
            return "eshop:cart:v1:" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
