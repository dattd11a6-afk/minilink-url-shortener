package com.minilink.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;

import java.net.URI;
import java.time.Duration;

public final class RedisConfig {
    private static final Logger logger = LoggerFactory.getLogger(RedisConfig.class);
    private static volatile JedisPool jedisPool;

    private RedisConfig() {
    }

    public static synchronized void init() {
        if (jedisPool != null && !jedisPool.isClosed()) {
            return;
        }

        JedisPoolConfig poolConfig = new JedisPoolConfig();
        poolConfig.setMaxTotal(16);
        poolConfig.setMaxIdle(8);
        poolConfig.setMinIdle(2);
        poolConfig.setMaxWait(Duration.ofMillis(1000));

        String redisUrl = env("REDIS_URL", "");
        if (!redisUrl.isEmpty()) {
            jedisPool = new JedisPool(poolConfig, URI.create(redisUrl), 2000);
            logger.info("JedisPool initialized via REDIS_URL");
            return;
        }

        String host = env("REDIS_HOST", "localhost");
        int port = parsePort(env("REDIS_PORT", "6379"), 6379);
        String password = env("REDIS_PASSWORD", "");
        boolean useSsl = Boolean.parseBoolean(env("REDIS_SSL", "false"));

        if (password.isEmpty()) {
            jedisPool = new JedisPool(poolConfig, host, port, 2000, useSsl);
        } else {
            jedisPool = new JedisPool(poolConfig, host, port, 2000, password, useSsl);
        }
        logger.info("JedisPool initialized for {}:{} ssl={}", host, port, useSsl);
    }

    public static Jedis getResource() {
        if (jedisPool == null || jedisPool.isClosed()) {
            init();
        }
        return jedisPool.getResource();
    }

    public static synchronized void close() {
        if (jedisPool != null && !jedisPool.isClosed()) {
            jedisPool.close();
            logger.info("JedisPool closed");
        }
    }

    private static int parsePort(String raw, int fallback) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String env(String key, String defaultValue) {
        String value = System.getenv(key);
        return (value == null || value.isBlank()) ? defaultValue : value.trim();
    }
}