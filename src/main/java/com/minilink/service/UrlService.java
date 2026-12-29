package com.minilink.service;

import com.minilink.model.Url;
import com.minilink.repository.UrlRepository;
import com.minilink.util.UrlValidator;

import java.sql.SQLException;
import java.time.LocalDateTime;

public class UrlService {
    private static final int MYSQL_DUPLICATE_KEY_CODE = 1062;
    private final UrlRepository urlRepository;

    public UrlService(UrlRepository urlRepository) {
        this.urlRepository = urlRepository;
    }

    public Url createShortUrl(String rawUrl, String customAlias, String title, LocalDateTime expiresAt, Integer redirectType)
            throws SQLException {
        String validUrl = UrlValidator.validateUrl(rawUrl);
        String validAlias = UrlValidator.validateAlias(customAlias);

        int finalRedirectType = (redirectType != null && redirectType == 301) ? 301 : 302;
        if (expiresAt != null && !expiresAt.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Thời gian hết hạn phải ở trong tương lai");
        }

        Url url = new Url();
        url.setOriginalUrl(validUrl);
        url.setShortCode(validAlias);
        url.setTitle((title == null || title.isBlank()) ? null : title.trim());
        url.setExpiresAt(expiresAt);
        url.setActive(true);
        url.setRedirectType(finalRedirectType);

        try {
            return urlRepository.create(url);
        } catch (SQLException e) {
            if (e.getErrorCode() == MYSQL_DUPLICATE_KEY_CODE) {
                throw new IllegalArgumentException("Alias '" + validAlias + "' đã tồn tại, vui lòng chọn tên khác");
            }
            throw e;
        }
    }
}