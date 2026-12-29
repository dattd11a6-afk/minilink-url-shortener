package com.minilink.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minilink.async.ClickEventExecutor;
import com.minilink.repository.AnalyticsRepository;
import com.minilink.service.CacheService;
import com.minilink.util.UrlValidator;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@WebServlet("/api/analytics/*")
public class AnalyticsServlet extends HttpServlet {
    private static final int MYSQL_DUPLICATE_KEY_CODE = 1062;
    private static final Logger logger = LoggerFactory.getLogger(AnalyticsServlet.class);

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AnalyticsRepository analyticsRepository = new AnalyticsRepository();
    private final CacheService cacheService = new CacheService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();

        try {
            switch (path) {
                case "/overview" -> {
                    String range = req.getParameter("range");
                    String start = req.getParameter("start");
                    String end = req.getParameter("end");
                    objectMapper.writeValue(resp.getWriter(), analyticsRepository.getOverview(range, start, end));
                }
                case "/counts" -> objectMapper.writeValue(resp.getWriter(), analyticsRepository.getStatusCounts());
                case "/cache" -> {
                    long hits = CacheService.getHitCount();
                    long misses = CacheService.getMissCount();
                    long total = hits + misses;
                    double hitRate = total == 0 ? 0.0 : Math.round((hits * 1000.0) / total) / 10.0;
                    objectMapper.writeValue(resp.getWriter(), Map.of(
                            "hits", hits,
                            "misses", misses,
                            "hitRate", hitRate,
                            "pendingQueue", ClickEventExecutor.getPendingCount(),
                            "activeThreads", ClickEventExecutor.getActiveThreads(),
                            "rejectedClicks", ClickEventExecutor.getRejectedCount()
                    ));
                }
                case "/url" -> {
                    String code = req.getParameter("code");
                    if (code == null || code.isBlank()) {
                        sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Thiếu tham số code");
                        return;
                    }
                    var detail = analyticsRepository.getUrlDetail(code.trim());
                    if (detail.isEmpty()) {
                        sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy mã rút gọn");
                        return;
                    }
                    objectMapper.writeValue(resp.getWriter(), detail.get());
                }
                case "/urls" -> {
                    String q = req.getParameter("q");
                    String status = req.getParameter("status");
                    String sort = req.getParameter("sort");
                    int page = parseInt(req.getParameter("page"), 1);
                    int size = Math.min(Math.max(parseInt(req.getParameter("size"), 10), 1), 500);
                    objectMapper.writeValue(resp.getWriter(), analyticsRepository.listUrlsPaged(q, status, sort, page, size));
                }

                case "/url-clicks" -> {
                    String code = req.getParameter("code");
                    if (code == null || code.isBlank()) {
                        sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Thiếu tham số code");
                        return;
                    }
                    String trimmed = code.trim();
                    List<String[]> rows = analyticsRepository.getClickHistoryRows(trimmed, 1000);
                    resp.setContentType("text/csv; charset=UTF-8");
                    resp.setHeader("Content-Disposition", "attachment; filename=\"minilink-clicks-" + trimmed.replaceAll("[^a-zA-Z0-9_-]", "") + ".csv\"");
                    var writer = resp.getWriter();
                    writer.write('\uFEFF');
                    writer.write("clicked_at,referer,device,browser\r\n");
                    for (String[] r : rows) {
                        writer.write(csvCell(r[0]) + "," + csvCell(r[1]) + "," + csvCell(r[2]) + "," + csvCell(r[3]) + "\r\n");
                    }
                }
                default -> sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Endpoint không tồn tại");
            }
        } catch (SQLException e) {
            logger.error("Analytics GET failed for path={}", path, e);
            sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Lỗi truy vấn thống kê");
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        if (!"/url".equals(path)) {
            sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Endpoint không tồn tại");
            return;
        }

        try {
            JsonNode body = objectMapper.readTree(req.getInputStream());
            if (body == null || !body.hasNonNull("currentCode") || !body.hasNonNull("originalUrl")) {
                sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Thiếu dữ liệu cập nhật");
                return;
            }

            String currentCode = body.get("currentCode").asText().trim();
            String rawNewCode = body.hasNonNull("newCode") ? body.get("newCode").asText() : currentCode;
            String validNewCode = UrlValidator.validateAlias(rawNewCode);
            if (validNewCode == null) validNewCode = currentCode;

            String validUrl = UrlValidator.validateUrl(body.get("originalUrl").asText());
            String title = body.hasNonNull("title") ? body.get("title").asText() : null;
            int redirectType = body.hasNonNull("redirectType") && body.get("redirectType").asInt() == 301 ? 301 : 302;

            LocalDateTime expiresAt = null;
            if (body.hasNonNull("expiresAt") && !body.get("expiresAt").asText().isBlank()) {
                expiresAt = LocalDateTime.parse(body.get("expiresAt").asText());
            }

            boolean updated = analyticsRepository.updateUrl(currentCode, validNewCode, validUrl, title, expiresAt, redirectType);
            if (!updated) {
                sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy liên kết để cập nhật");
                return;
            }

            cacheService.evictUrl(currentCode);
            if (!currentCode.equals(validNewCode)) {
                cacheService.evictUrl(validNewCode);
            }

            objectMapper.writeValue(resp.getWriter(), Map.of("status", "updated", "shortCode", validNewCode));
        } catch (IllegalArgumentException | DateTimeParseException e) {
            sendError(resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            if (e.getErrorCode() == MYSQL_DUPLICATE_KEY_CODE) {
                sendError(resp, HttpServletResponse.SC_CONFLICT, "Tên mã rút gọn mới đã tồn tại, vui lòng chọn tên khác");
                return;
            }
            logger.error("Update URL failed", e);
            sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Lỗi cập nhật liên kết");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();

        try {
            switch (path) {
                case "/toggle" -> {
                    String code = req.getParameter("code");
                    if (code == null || code.isBlank()) {
                        sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Thiếu tham số code");
                        return;
                    }
                    String trimmed = code.trim();
                    if (!analyticsRepository.toggleActive(trimmed)) {
                        sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy liên kết");
                        return;
                    }
                    cacheService.evictUrl(trimmed);
                    objectMapper.writeValue(resp.getWriter(), Map.of("status", "ok", "code", trimmed));
                }
                case "/restore" -> {
                    String code = req.getParameter("code");
                    if (code == null || code.isBlank()) {
                        sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Thiếu tham số code");
                        return;
                    }
                    String trimmed = code.trim();
                    if (!analyticsRepository.restore(trimmed)) {
                        sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy liên kết trong thùng rác");
                        return;
                    }
                    cacheService.evictUrl(trimmed);
                    objectMapper.writeValue(resp.getWriter(), Map.of("status", "restored", "code", trimmed));
                }
                case "/bulk" -> {
                    JsonNode body = objectMapper.readTree(req.getInputStream());
                    if (body == null || !body.hasNonNull("action") || !body.has("codes")) {
                        sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Thiếu action hoặc danh sách mã");
                        return;
                    }
                    String action = body.get("action").asText().trim();
                    List<String> codes = new ArrayList<>();
                    body.get("codes").forEach(n -> {
                        if (n.isTextual() && !n.asText().isBlank()) codes.add(n.asText().trim());
                    });
                    if (codes.isEmpty() || codes.size() > 200) {
                        sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Chọn từ 1 đến 200 liên kết mỗi lần thao tác");
                        return;
                    }
                    int affected = analyticsRepository.bulkAction(action, codes);
                    codes.forEach(cacheService::evictUrl);
                    objectMapper.writeValue(resp.getWriter(), Map.of("affected", affected, "requested", codes.size()));
                }
                default -> sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Endpoint không tồn tại");
            }
        } catch (IllegalArgumentException e) {
            sendError(resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            logger.error("Analytics POST failed for path={}", path, e);
            sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Lỗi xử lý thao tác");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String code = req.getParameter("code");
        if (code == null || code.isBlank()) {
            sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Thiếu tham số code");
            return;
        }
        boolean permanent = "true".equalsIgnoreCase(req.getParameter("permanent"));
        String trimmed = code.trim();

        try {
            boolean done = permanent
                    ? analyticsRepository.deletePermanently(trimmed)
                    : analyticsRepository.softDelete(trimmed);
            if (!done) {
                sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy liên kết");
                return;
            }
            cacheService.evictUrl(trimmed);
            objectMapper.writeValue(resp.getWriter(), Map.of(
                    "status", permanent ? "deleted_permanently" : "trashed",
                    "code", trimmed
            ));
        } catch (SQLException e) {
            logger.error("Delete failed for code={}", trimmed, e);
            sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Lỗi xóa liên kết");
        }
    }

    private int parseInt(String raw, int fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void sendError(HttpServletResponse resp, int status, String message) throws IOException {
        resp.setStatus(status);
        objectMapper.writeValue(resp.getWriter(), Map.of("error", message));
    }

    private String csvCell(String v) {
        String s = v == null ? "" : v;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}