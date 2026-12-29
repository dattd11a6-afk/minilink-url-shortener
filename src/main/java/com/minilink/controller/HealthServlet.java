package com.minilink.controller;

import com.minilink.config.DatabaseConfig;
import com.minilink.config.RedisConfig;
import com.minilink.service.CacheService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

@WebServlet("/health")
public class HealthServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(HealthServlet.class);

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/plain; charset=UTF-8");

        boolean dbOk = false;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1");
             ResultSet rs = ps.executeQuery()) {
            dbOk = rs.next();
        } catch (Exception e) {
            logger.error("Database health check failed", e);
        }

        boolean redisOk = false;
        try (Jedis jedis = RedisConfig.getResource()) {
            redisOk = "PONG".equalsIgnoreCase(jedis.ping());
        } catch (Exception e) {
            logger.warn("Redis health check failed: {}", e.getMessage());
        }

        long hits = CacheService.getHitCount();
        long misses = CacheService.getMissCount();
        long total = hits + misses;
        double hitRate = total == 0 ? 0.0 : (hits * 100.0 / total);

        if (!dbOk) {
            resp.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
        resp.getWriter().printf(
                "MiniLink OK | DB: %s | Redis: %s | Cache Hit: %d, Miss: %d (%.1f%%)%n",
                dbOk ? "OK" : "ERROR",
                redisOk ? "OK" : "DOWN (Fallback DB)",
                hits, misses, hitRate
        );
    }
}