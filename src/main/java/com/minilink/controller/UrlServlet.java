package com.minilink.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minilink.model.Url;
import com.minilink.repository.UrlRepository;
import com.minilink.service.UrlService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

@WebServlet("/api/urls")
public class UrlServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(UrlServlet.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final UrlService urlService = new UrlService(new UrlRepository());

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");

        try {
            JsonNode body = objectMapper.readTree(req.getInputStream());
            if (body == null || !body.has("originalUrl")) {
                sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Thiếu trường originalUrl");
                return;
            }

            String originalUrl = body.path("originalUrl").asText(null);
            String customAlias = body.hasNonNull("customAlias") ? body.get("customAlias").asText() : null;
            String title = body.hasNonNull("title") ? body.get("title").asText() : null;
            Integer redirectType = body.hasNonNull("redirectType") ? body.get("redirectType").asInt() : 302;

            LocalDateTime expiresAt = null;
            if (body.hasNonNull("expiresAt") && !body.get("expiresAt").asText().isBlank()) {
                expiresAt = LocalDateTime.parse(body.get("expiresAt").asText());
            }

            Url created = urlService.createShortUrl(originalUrl, customAlias, title, expiresAt, redirectType);
            String shortUrl = buildBaseUrl(req) + "/s/" + created.getShortCode();

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", created.getId());
            result.put("shortCode", created.getShortCode());
            result.put("shortUrl", shortUrl);
            result.put("originalUrl", created.getOriginalUrl());
            result.put("redirectType", created.getRedirectType());

            resp.setStatus(HttpServletResponse.SC_CREATED);
            objectMapper.writeValue(resp.getWriter(), result);
        } catch (IllegalArgumentException | DateTimeParseException e) {
            sendError(resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            logger.error("Failed to create short URL", e);
            sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Lỗi hệ thống khi tạo link rút gọn");
        }
    }

    private String buildBaseUrl(HttpServletRequest req) {
        int port = req.getServerPort();
        String portPart = (port == 80 || port == 443) ? "" : ":" + port;
        return req.getScheme() + "://" + req.getServerName() + portPart + req.getContextPath();
    }

    private void sendError(HttpServletResponse resp, int status, String message) throws IOException {
        resp.setStatus(status);
        objectMapper.writeValue(resp.getWriter(), Map.of("error", message));
    }
}