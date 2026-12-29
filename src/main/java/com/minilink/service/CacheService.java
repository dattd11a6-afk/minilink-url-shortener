package com.minilink.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.minilink.config.RedisConfig;
import com.minilink.model.Url;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;

import java.time.Instant;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.LongAdder;

public class CacheService {
    private static final Logger logger = LoggerFactory.getLogger(CacheService.class);
    private static final String KEY_PREFIX = "minilink:url:";
    private static final long DEFAULT_TTL_SECONDS = 600; // 10 phút

    private static final LongAdder hitCount = new LongAdder();
    private static final LongAdder missCount = new LongAdder();

    private final ObjectMapper objectMapper = new ObjectMapper();

    private record CachedUrl(Long id, String shortCode, String originalUrl, int redirectType, Long expiresAtEpochSec) {}

    public Optional<Url> getUrl(String shortCode) {
        try (Jedis jedis = RedisConfig.getResource()) {
            String json = jedis.get(KEY_PREFIX + shortCode);
            if (json == null) {
                missCount.increment();
                return Optional.empty();
            }

            CachedUrl cached = objectMapper.readValue(json, CachedUrl.class);
            // Không trả về nếu metadata cho thấy đã hết hạn
            if (cached.expiresAtEpochSec() != null && cached.expiresAtEpochSec() <= nowEpochSec()) {
                jedis.del(KEY_PREFIX + shortCode);
                missCount.increment();
                return Optional.empty();
            }

            hitCount.increment();
            Url url = new Url();
            url.setId(cached.id());
            url.setShortCode(cached.shortCode());
            url.setOriginalUrl(cached.originalUrl());
            url.setRedirectType(cached.redirectType());
            url.setActive(true);
            return Optional.of(url);
        } catch (Exception e) {
            logger.warn("Redis GET failed for shortCode={}, falling back to DB: {}", shortCode, e.getMessage());
            missCount.increment();
            return Optional.empty();
        }
    }

    public void putUrl(Url url) {
        if (url == null || !url.isActive()) {
            return;
        }
        long ttl = DEFAULT_TTL_SECONDS + ThreadLocalRandom.current().nextLong(0, 60);
        Long expiresEpoch = null;

        if (url.getExpiresAt() != null) {
            long remaining = Duration.between(LocalDateTime.now(), url.getExpiresAt()).getSeconds();
            if (remaining <= 0) {
                return; // Không cache URL đã hết hạn
            }
            ttl = Math.min(ttl, remaining);
            expiresEpoch = nowEpochSec() + remaining;
        }

        try (Jedis jedis = RedisConfig.getResource()) {
            CachedUrl payload = new CachedUrl(
                    url.getId(),
                    url.getShortCode(),
                    url.getOriginalUrl(),
                    url.getRedirectType(),
                    expiresEpoch
            );
            jedis.setex(KEY_PREFIX + url.getShortCode(), ttl, objectMapper.writeValueAsString(payload));
        } catch (Exception e) {
            logger.warn("Redis SETEX failed for shortCode={}: {}", url.getShortCode(), e.getMessage());
        }
    }

    public void evictUrl(String shortCode) {
        try (Jedis jedis = RedisConfig.getResource()) {
            jedis.del(KEY_PREFIX + shortCode);
        } catch (Exception e) {
            logger.warn("Redis DEL failed for shortCode={}: {}", shortCode, e.getMessage());
        }
    }

    public static long getHitCount() { return hitCount.sum(); }
    public static long getMissCount() { return missCount.sum(); }

    private static long nowEpochSec() {
        return Instant.now().getEpochSecond();
    }
}
