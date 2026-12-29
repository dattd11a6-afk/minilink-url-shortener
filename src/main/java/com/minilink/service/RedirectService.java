package com.minilink.service;

import com.minilink.model.Url;
import com.minilink.repository.UrlRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

public class RedirectService {
    private static final Logger logger = LoggerFactory.getLogger(RedirectService.class);
    private final UrlRepository urlRepository;
    private final CacheService cacheService;

    public RedirectService(UrlRepository urlRepository) {
        this(urlRepository, new CacheService());
    }

    public RedirectService(UrlRepository urlRepository, CacheService cacheService) {
        this.urlRepository = urlRepository;
        this.cacheService = cacheService;
    }

    public enum Status {
        OK, NOT_FOUND, GONE
    }

    public record Resolution(Status status, Url url) {}

    public Resolution resolve(String shortCode) throws SQLException {
        // 1. Hỏi Redis trước
        Optional<Url> cached = cacheService.getUrl(shortCode);
        if (cached.isPresent()) {
            logger.debug("Cache HIT for shortCode={}", shortCode);
            return new Resolution(Status.OK, cached.get());
        }

        // 2. Cache Miss -> truy vấn MySQL
        logger.debug("Cache MISS for shortCode={}", shortCode);
        Optional<Url> found = urlRepository.findByShortCode(shortCode);
        if (found.isEmpty()) {
            return new Resolution(Status.NOT_FOUND, null);
        }

        Url url = found.get();
        if (!url.isActive()) {
            return new Resolution(Status.GONE, null);
        }
        if (url.getExpiresAt() != null && !url.getExpiresAt().isAfter(LocalDateTime.now())) {
            return new Resolution(Status.GONE, null);
        }

        // 3. Ghi vào Redis cho các request sau
        cacheService.putUrl(url);
        return new Resolution(Status.OK, url);
    }
}