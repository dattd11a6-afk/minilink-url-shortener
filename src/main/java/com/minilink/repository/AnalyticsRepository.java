package com.minilink.repository;

import com.minilink.config.DatabaseConfig;
import com.minilink.model.UrlStatistics.*;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class AnalyticsRepository {
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    public StatusCounts getStatusCounts() throws SQLException {
        String sql = """
                SELECT
                    SUM(CASE WHEN deleted_at IS NULL THEN 1 ELSE 0 END) AS all_cnt,
                    SUM(CASE WHEN deleted_at IS NULL AND is_active = TRUE AND (expires_at IS NULL OR expires_at > NOW()) THEN 1 ELSE 0 END) AS active_cnt,
                    SUM(CASE WHEN deleted_at IS NULL AND is_active = FALSE THEN 1 ELSE 0 END) AS inactive_cnt,
                    SUM(CASE WHEN deleted_at IS NULL AND is_active = TRUE AND expires_at IS NOT NULL AND expires_at <= NOW() THEN 1 ELSE 0 END) AS expired_cnt,
                    SUM(CASE WHEN deleted_at IS NOT NULL THEN 1 ELSE 0 END) AS trash_cnt
                FROM urls
                """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return new StatusCounts(
                        rs.getLong("all_cnt"),
                        rs.getLong("active_cnt"),
                        rs.getLong("inactive_cnt"),
                        rs.getLong("expired_cnt"),
                        rs.getLong("trash_cnt")
                );
            }
            return new StatusCounts(0, 0, 0, 0, 0);
        }
    }

    public Overview getOverview(String range, String startParam, String endParam) throws SQLException {
        LocalDate today = LocalDate.now(VN_ZONE);
        String safeRange = (range == null || range.isBlank()) ? "7d" : range.trim().toLowerCase();
        LocalDate startDate;
        LocalDate endDate = today;

        switch (safeRange) {
            case "24h" -> startDate = today;
            case "30d" -> startDate = today.minusDays(29);
            case "90d" -> startDate = today.minusDays(89);
            case "custom" -> {
                startDate = parseLocalDate(startParam, today.minusDays(6));
                endDate = parseLocalDate(endParam, today);
                if (endDate.isBefore(startDate)) {
                    LocalDate tmp = startDate;
                    startDate = endDate;
                    endDate = tmp;
                }
            }
            default -> {
                safeRange = "7d";
                startDate = today.minusDays(6);
            }
        }

        Timestamp rangeStart = Timestamp.valueOf(startDate.atStartOfDay());
        Timestamp rangeEnd = Timestamp.valueOf(endDate.plusDays(1).atStartOfDay());

        long totalUrls = 0, activeUrls = 0, disabledUrls = 0, expiredUrls = 0;
        long totalClicks = 0, clicksToday = 0, clicksInRange = 0;

        String urlSummarySql = """
                SELECT COUNT(*) AS total,
                       SUM(CASE WHEN is_active = TRUE AND (expires_at IS NULL OR expires_at > NOW()) THEN 1 ELSE 0 END) AS active_cnt,
                       SUM(CASE WHEN is_active = FALSE THEN 1 ELSE 0 END) AS disabled_cnt,
                       SUM(CASE WHEN is_active = TRUE AND expires_at IS NOT NULL AND expires_at <= NOW() THEN 1 ELSE 0 END) AS expired_cnt
                FROM urls
                WHERE deleted_at IS NULL
                """;
        String clickSummarySql = """
                SELECT COUNT(*) AS total,
                       SUM(CASE WHEN c.clicked_at >= CURDATE() THEN 1 ELSE 0 END) AS today_cnt,
                       SUM(CASE WHEN c.clicked_at >= ? AND c.clicked_at < ? THEN 1 ELSE 0 END) AS range_cnt
                FROM click_events c
                INNER JOIN urls u ON u.id = c.url_id
                WHERE u.deleted_at IS NULL
                """;
        String dailySql = """
                SELECT DATE(c.clicked_at) AS d, COUNT(*) AS cnt
                FROM click_events c
                INNER JOIN urls u ON u.id = c.url_id
                WHERE u.deleted_at IS NULL AND c.clicked_at >= ? AND c.clicked_at < ?
                GROUP BY DATE(c.clicked_at)
                ORDER BY d ASC
                """;
        String topUrlSql = """
                SELECT u.short_code, u.original_url, COUNT(c.id) AS clicks
                FROM urls u
                LEFT JOIN click_events c
                    ON c.url_id = u.id AND c.clicked_at >= ? AND c.clicked_at < ?
                WHERE u.deleted_at IS NULL
                GROUP BY u.id, u.short_code, u.original_url
                ORDER BY clicks DESC, u.id DESC
                LIMIT 5
                """;

        try (Connection conn = DatabaseConfig.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(urlSummarySql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    totalUrls = rs.getLong("total");
                    activeUrls = rs.getLong("active_cnt");
                    disabledUrls = rs.getLong("disabled_cnt");
                    expiredUrls = rs.getLong("expired_cnt");
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(clickSummarySql)) {
                ps.setTimestamp(1, rangeStart);
                ps.setTimestamp(2, rangeEnd);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        totalClicks = rs.getLong("total");
                        clicksToday = rs.getLong("today_cnt");
                        clicksInRange = rs.getLong("range_cnt");
                    }
                }
            }

            List<DailyCount> daily = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(dailySql)) {
                ps.setTimestamp(1, rangeStart);
                ps.setTimestamp(2, rangeEnd);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        daily.add(new DailyCount(rs.getString("d"), rs.getLong("cnt")));
                    }
                }
            }

            List<TopUrl> topUrls = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(topUrlSql)) {
                ps.setTimestamp(1, rangeStart);
                ps.setTimestamp(2, rangeEnd);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        topUrls.add(new TopUrl(rs.getString("short_code"), rs.getString("original_url"), rs.getLong("clicks")));
                    }
                }
            }

            return new Overview(
                    totalUrls, activeUrls, disabledUrls, expiredUrls,
                    totalClicks, clicksToday, clicksInRange,
                    safeRange, startDate.toString(), endDate.toString(),
                    daily, topUrls
            );
        }
    }

    public Optional<UrlDetail> getUrlDetail(String shortCode) throws SQLException {
        String findSql = "SELECT id, short_code, original_url, is_active FROM urls WHERE short_code = ?";
        String statsSql = """
                SELECT COUNT(*) AS total,
                       COUNT(DISTINCT ip_hash) AS uniq,
                       SUM(CASE WHEN clicked_at >= DATE_SUB(NOW(), INTERVAL 24 HOUR) THEN 1 ELSE 0 END) AS c24h,
                       SUM(CASE WHEN clicked_at >= DATE_SUB(NOW(), INTERVAL 7 DAY) THEN 1 ELSE 0 END) AS c7d,
                       SUM(CASE WHEN clicked_at >= DATE_SUB(NOW(), INTERVAL 30 DAY) THEN 1 ELSE 0 END) AS c30d
                FROM click_events
                WHERE url_id = ?
                """;
        String dailySql = """
                SELECT DATE(clicked_at) AS d, COUNT(*) AS c
                FROM click_events
                WHERE url_id = ? AND clicked_at >= DATE_SUB(CURDATE(), INTERVAL 29 DAY)
                GROUP BY DATE(clicked_at)
                ORDER BY d ASC
                """;
        String hourlySql = """
                SELECT HOUR(clicked_at) AS h, COUNT(*) AS c
                FROM click_events
                WHERE url_id = ? AND clicked_at >= DATE_SUB(NOW(), INTERVAL 24 HOUR)
                GROUP BY HOUR(clicked_at)
                ORDER BY h ASC
                """;
        String refererSql = """
                SELECT COALESCE(NULLIF(referer, ''), 'Direct') AS ref_label, COUNT(*) AS c
                FROM click_events
                WHERE url_id = ?
                GROUP BY ref_label
                ORDER BY c DESC
                LIMIT 5
                """;
        String uaSql = "SELECT user_agent FROM click_events WHERE url_id = ? ORDER BY id DESC LIMIT 2000";

        try (Connection conn = DatabaseConfig.getConnection()) {
            long urlId;
            String orig;
            boolean active;
            try (PreparedStatement ps = conn.prepareStatement(findSql)) {
                ps.setString(1, shortCode);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return Optional.empty();
                    urlId = rs.getLong("id");
                    orig = rs.getString("original_url");
                    active = rs.getBoolean("is_active");
                }
            }

            long total = 0, uniq = 0, c24h = 0, c7d = 0, c30d = 0;
            try (PreparedStatement ps = conn.prepareStatement(statsSql)) {
                ps.setLong(1, urlId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        total = rs.getLong("total");
                        uniq = rs.getLong("uniq");
                        c24h = rs.getLong("c24h");
                        c7d = rs.getLong("c7d");
                        c30d = rs.getLong("c30d");
                    }
                }
            }

            List<DailyCount> daily = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(dailySql)) {
                ps.setLong(1, urlId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) daily.add(new DailyCount(rs.getString("d"), rs.getLong("c")));
                }
            }

            List<HourlyCount> hourly = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(hourlySql)) {
                ps.setLong(1, urlId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) hourly.add(new HourlyCount(rs.getInt("h"), rs.getLong("c")));
                }
            }

            List<LabelCount> referers = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(refererSql)) {
                ps.setLong(1, urlId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) referers.add(new LabelCount(rs.getString("ref_label"), rs.getLong("c")));
                }
            }

            Map<String, Long> deviceMap = new LinkedHashMap<>();
            Map<String, Long> browserMap = new LinkedHashMap<>();
            Map<String, Long> osMap = new LinkedHashMap<>();
            try (PreparedStatement ps = conn.prepareStatement(uaSql)) {
                ps.setLong(1, urlId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String ua = rs.getString("user_agent");
                        deviceMap.merge(detectDevice(ua), 1L, Long::sum);
                        browserMap.merge(detectBrowser(ua), 1L, Long::sum);
                    }
                }
            }

            return Optional.of(new UrlDetail(
                    urlId, shortCode, orig, active,
                    total, uniq, c24h, c7d, c30d,
                    daily, hourly, referers,
                    toSortedLabels(deviceMap),
                    toSortedLabels(browserMap),
                    toSortedLabels(osMap)
            ));
        }
    }

    public List<String[]> getClickHistoryRows(String shortCode, int limit) throws SQLException {
        String sql = """
                SELECT c.clicked_at, COALESCE(NULLIF(c.referer, ''), 'Direct') AS ref_val, c.user_agent
                FROM click_events c
                INNER JOIN urls u ON u.id = c.url_id
                WHERE u.short_code = ?
                ORDER BY c.clicked_at DESC
                LIMIT ?
                """;
        List<String[]> rows = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, shortCode);
            ps.setInt(2, Math.min(Math.max(limit, 1), 1000));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String ua = rs.getString("user_agent");
                    rows.add(new String[]{
                            tsToStr(rs.getTimestamp("clicked_at")),
                            rs.getString("ref_val"),
                            detectDevice(ua),
                            detectBrowser(ua)
                    });
                }
            }
        }
        return rows;
    }

    public PagedUrls listUrlsPaged(String search, String status, String sort, int page, int size) throws SQLException {
        StringBuilder where = new StringBuilder("WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if ("trash".equals(status)) {
            where.append("AND u.deleted_at IS NOT NULL ");
        } else {
            where.append("AND u.deleted_at IS NULL ");
            if ("active".equals(status)) {
                where.append("AND u.is_active = TRUE AND (u.expires_at IS NULL OR u.expires_at > NOW()) ");
            } else if ("inactive".equals(status)) {
                where.append("AND u.is_active = FALSE ");
            } else if ("expired".equals(status)) {
                where.append("AND u.is_active = TRUE AND u.expires_at IS NOT NULL AND u.expires_at <= NOW() ");
            }
        }

        if (search != null && !search.isBlank()) {
            where.append("AND (u.short_code LIKE ? OR u.original_url LIKE ? OR u.title LIKE ?) ");
            String pattern = "%" + search.trim() + "%";
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }

        String orderBy = switch (sort == null ? "newest" : sort) {
            case "oldest" -> "u.id ASC";
            case "clicks_desc" -> "total_clicks DESC, u.id DESC";
            case "clicks_asc" -> "total_clicks ASC, u.id DESC";
            case "expires_asc" -> "CASE WHEN u.expires_at IS NULL THEN 1 ELSE 0 END ASC, u.expires_at ASC, u.id DESC";
            default -> "u.id DESC";
        };

        String countSql = "SELECT COUNT(*) FROM urls u " + where;
        String dataSql = "SELECT u.id, u.short_code, u.original_url, u.title, u.created_at, u.updated_at, " +
                "u.expires_at, u.deleted_at, u.is_active, u.redirect_type, COUNT(c.id) AS total_clicks " +
                "FROM urls u LEFT JOIN click_events c ON c.url_id = u.id " +
                where +
                "GROUP BY u.id, u.short_code, u.original_url, u.title, u.created_at, u.updated_at, " +
                "u.expires_at, u.deleted_at, u.is_active, u.redirect_type " +
                "ORDER BY " + orderBy + " LIMIT ? OFFSET ?";

        long totalItems = 0;
        List<UrlListItem> items = new ArrayList<>();
        int safeSize = Math.max(size, 1);

        try (Connection conn = DatabaseConfig.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(countSql)) {
                for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) totalItems = rs.getLong(1);
                }
            }

            int totalPages = totalItems == 0 ? 1 : (int) Math.ceil((double) totalItems / safeSize);
            int safePage = Math.min(Math.max(page, 1), totalPages);
            int offset = (safePage - 1) * safeSize;

            try (PreparedStatement ps = conn.prepareStatement(dataSql)) {
                int idx = 1;
                for (Object p : params) ps.setObject(idx++, p);
                ps.setInt(idx++, safeSize);
                ps.setInt(idx, offset);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        items.add(new UrlListItem(
                                rs.getLong("id"),
                                rs.getString("short_code"),
                                rs.getString("original_url"),
                                rs.getString("title"),
                                tsToStr(rs.getTimestamp("created_at")),
                                tsToStr(rs.getTimestamp("updated_at")),
                                tsToStr(rs.getTimestamp("expires_at")),
                                tsToStr(rs.getTimestamp("deleted_at")),
                                rs.getBoolean("is_active"),
                                rs.getInt("redirect_type"),
                                rs.getLong("total_clicks")
                        ));
                    }
                }
            }

            return new PagedUrls(items, safePage, safeSize, totalItems, totalPages);
        }
    }

    public boolean updateUrl(String currentCode, String newCode, String originalUrl,
                             String title, LocalDateTime expiresAt, int redirectType) throws SQLException {
        String sql = """
                UPDATE urls
                SET short_code = ?, original_url = ?, title = ?, expires_at = ?, redirect_type = ?, updated_at = NOW()
                WHERE short_code = ? AND deleted_at IS NULL
                """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newCode);
            ps.setString(2, originalUrl);
            ps.setString(3, (title == null || title.isBlank()) ? null : title.trim());
            if (expiresAt != null) {
                ps.setTimestamp(4, Timestamp.valueOf(expiresAt));
            } else {
                ps.setNull(4, Types.TIMESTAMP);
            }
            ps.setInt(5, redirectType == 301 ? 301 : 302);
            ps.setString(6, currentCode);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean toggleActive(String shortCode) throws SQLException {
        String sql = "UPDATE urls SET is_active = NOT is_active, updated_at = NOW() WHERE short_code = ? AND deleted_at IS NULL";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, shortCode);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean softDelete(String shortCode) throws SQLException {
        String sql = "UPDATE urls SET deleted_at = NOW(), updated_at = NOW() WHERE short_code = ? AND deleted_at IS NULL";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, shortCode);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean restore(String shortCode) throws SQLException {
        String sql = "UPDATE urls SET deleted_at = NULL, updated_at = NOW() WHERE short_code = ? AND deleted_at IS NOT NULL";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, shortCode);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean deletePermanently(String shortCode) throws SQLException {
        String sql = "DELETE FROM urls WHERE short_code = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, shortCode);
            return ps.executeUpdate() > 0;
        }
    }

    public int bulkAction(String action, List<String> codes) throws SQLException {
        if (codes == null || codes.isEmpty()) return 0;
        String placeholders = String.join(",", Collections.nCopies(codes.size(), "?"));
        String sql = switch (action) {
            case "enable" -> "UPDATE urls SET is_active = TRUE, updated_at = NOW() WHERE deleted_at IS NULL AND short_code IN (" + placeholders + ")";
            case "disable" -> "UPDATE urls SET is_active = FALSE, updated_at = NOW() WHERE deleted_at IS NULL AND short_code IN (" + placeholders + ")";
            case "trash" -> "UPDATE urls SET deleted_at = NOW(), updated_at = NOW() WHERE deleted_at IS NULL AND short_code IN (" + placeholders + ")";
            case "restore" -> "UPDATE urls SET deleted_at = NULL, updated_at = NOW() WHERE deleted_at IS NOT NULL AND short_code IN (" + placeholders + ")";
            case "hard_delete" -> "DELETE FROM urls WHERE short_code IN (" + placeholders + ")";
            default -> throw new IllegalArgumentException("Thao tác hàng loạt không hợp lệ: " + action);
        };

        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < codes.size(); i++) {
                ps.setString(i + 1, codes.get(i));
            }
            return ps.executeUpdate();
        }
    }

    private List<LabelCount> toSortedLabels(Map<String, Long> map) {
        return map.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> new LabelCount(e.getKey(), e.getValue()))
                .toList();
    }

    private String detectDevice(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return "Không xác định";
        String ua = userAgent.toLowerCase();
        if (ua.contains("ipad") || ua.contains("tablet")) return "Máy tính bảng";
        if (ua.contains("mobi") || ua.contains("android") || ua.contains("iphone")) return "Điện thoại";
        if (ua.contains("windows") || ua.contains("macintosh") || ua.contains("linux")) return "Máy tính";
        return "Khác";
    }

    private String detectBrowser(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return "Không xác định";
        String ua = userAgent.toLowerCase();
        if (ua.contains("edg/")) return "Edge";
        if (ua.contains("opr/") || ua.contains("opera")) return "Opera";
        if (ua.contains("chrome/") || ua.contains("crios/")) return "Chrome";
        if (ua.contains("firefox/") || ua.contains("fxios/")) return "Firefox";
        if (ua.contains("safari/")) return "Safari";
        return "Khác";
    }

    private String detectOs(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return "Không xác định";
        String ua = userAgent.toLowerCase();
        if (ua.contains("windows")) return "Windows";
        if (ua.contains("android")) return "Android";
        if (ua.contains("iphone") || ua.contains("ipad") || ua.contains("ipod")) return "iOS";
        if (ua.contains("mac os x") || ua.contains("macintosh")) return "macOS";
        if (ua.contains("linux")) return "Linux";
        return "Khác";
    }

    private LocalDate parseLocalDate(String raw, LocalDate fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private String tsToStr(Timestamp ts) {
        return ts != null ? ts.toLocalDateTime().toString() : null;
    }
}