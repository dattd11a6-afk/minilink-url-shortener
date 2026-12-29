package com.minilink.util;

import java.net.URI;
import java.util.regex.Pattern;

public final class UrlValidator {
    private static final int MAX_URL_LENGTH = 2048;
    private static final Pattern ALIAS_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{3,20}$");

    private UrlValidator() {}

    public static String validateUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("URL không được để trống");
        }
        String trimmed = rawUrl.trim();
        if (trimmed.length() > MAX_URL_LENGTH) {
            throw new IllegalArgumentException("URL vượt quá " + MAX_URL_LENGTH + " ký tự");
        }
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
                throw new IllegalArgumentException("Chỉ chấp nhận URL bắt đầu bằng http:// hoặc https://");
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                throw new IllegalArgumentException("URL thiếu tên miền hợp lệ");
            }
            return trimmed;
        } catch (IllegalArgumentException e) {
            if (e.getMessage() != null && e.getMessage().startsWith("Chỉ chấp nhận")) {
                throw e;
            }
            throw new IllegalArgumentException("URL không đúng định dạng");
        }
    }

    public static String validateAlias(String customAlias) {
        if (customAlias == null || customAlias.isBlank()) {
            return null;
        }
        String trimmed = customAlias.trim();
        if (!ALIAS_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Alias chỉ gồm chữ, số, '_', '-' và dài 3-20 ký tự");
        }
        return trimmed;
    }
}