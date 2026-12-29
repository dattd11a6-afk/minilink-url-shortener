package com.minilink.service;

import com.minilink.config.RedisConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;

import java.util.List;

public class RateLimitService {
    private static final Logger logger = LoggerFactory.getLogger(RateLimitService.class);
    private static final String KEY_PREFIX = "minilink:ratelimit:";

    // Atomic Fixed Window: tăng bộ đếm, gắn TTL khi tạo key lần đầu, trả về {count, ttl}
    private static final String LUA_SCRIPT = """
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[1])
            end
            local ttl = redis.call('TTL', KEYS[1])
            if ttl < 0 then
                redis.call('EXPIRE', KEYS[1], ARGV[1])
                ttl = tonumber(ARGV[1])
            end
            return {current, ttl}
            """;

    private final int maxRequests;
    private final int windowSeconds;

    public RateLimitService() {
        this.maxRequests = envInt("RATE_LIMIT_MAX_REQUESTS", 10);
        this.windowSeconds = envInt("RATE_LIMIT_WINDOW_SECONDS", 60);
    }

    public record RateLimitResult(boolean allowed, int limit, int remaining, long retryAfterSeconds) {}

    @SuppressWarnings("unchecked")
    public RateLimitResult check(String clientKey) {
        String redisKey = KEY_PREFIX + clientKey;
        try (Jedis jedis = RedisConfig.getResource()) {
            List<Long> res = (List<Long>) jedis.eval(
                    LUA_SCRIPT,
                    List.of(redisKey),
                    List.of(String.valueOf(windowSeconds))
            );
            long current = res.get(0);
            long ttl = Math.max(res.get(1), 1);
            boolean allowed = current <= maxRequests;
            int remaining = (int) Math.max(maxRequests - current, 0);
            return new RateLimitResult(allowed, maxRequests, remaining, allowed ? 0 : ttl);
        } catch (Exception e) {
            // Redis lỗi thì tạm cho qua để không làm chết chức năng tạo link
            logger.warn("Redis rate limit failed for key={}, allowing request: {}", clientKey, e.getMessage());
            return new RateLimitResult(true, maxRequests, maxRequests, 0);
        }
    }

    private static int envInt(String key, int defaultValue) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            return parsed > 0 ? parsed : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}