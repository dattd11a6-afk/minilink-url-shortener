package com.minilink.repository;

import com.minilink.config.DatabaseConfig;
import com.minilink.model.Url;
import com.minilink.util.Base62Util;

import java.sql.*;
import java.util.Optional;

public class UrlRepository {

    public Url create(Url url) throws SQLException {
        boolean hasAlias = url.getShortCode() != null && !url.getShortCode().isBlank();
        String insertSql = "INSERT INTO urls (short_code, original_url, title, expires_at, is_active, redirect_type) " +
                "VALUES (?, ?, ?, ?, ?, ?)";
        String updateCodeSql = "UPDATE urls SET short_code = ? WHERE id = ?";

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, hasAlias ? url.getShortCode() : null);
                ps.setString(2, url.getOriginalUrl());
                ps.setString(3, url.getTitle());
                if (url.getExpiresAt() != null) {
                    ps.setTimestamp(4, Timestamp.valueOf(url.getExpiresAt()));
                } else {
                    ps.setNull(4, Types.TIMESTAMP);
                }
                ps.setBoolean(5, url.isActive());
                ps.setInt(6, url.getRedirectType());
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Không lấy được AUTO_INCREMENT id");
                    }
                    url.setId(keys.getLong(1));
                }

                if (!hasAlias) {
                    String generatedCode = Base62Util.encode(url.getId());
                    try (PreparedStatement updatePs = conn.prepareStatement(updateCodeSql)) {
                        updatePs.setString(1, generatedCode);
                        updatePs.setLong(2, url.getId());
                        updatePs.executeUpdate();
                    }
                    url.setShortCode(generatedCode);
                }

                conn.commit();
                return url;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    public Optional<Url> findByShortCode(String shortCode) throws SQLException {
        String sql = "SELECT id, short_code, original_url, title, created_at, expires_at, is_active, redirect_type " +
                "FROM urls WHERE short_code = ? AND deleted_at IS NULL";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, shortCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    private Url mapRow(ResultSet rs) throws SQLException {
        Url url = new Url();
        url.setId(rs.getLong("id"));
        url.setShortCode(rs.getString("short_code"));
        url.setOriginalUrl(rs.getString("original_url"));
        url.setTitle(rs.getString("title"));
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            url.setCreatedAt(created.toLocalDateTime());
        }
        Timestamp expires = rs.getTimestamp("expires_at");
        if (expires != null) {
            url.setExpiresAt(expires.toLocalDateTime());
        }
        url.setActive(rs.getBoolean("is_active"));
        url.setRedirectType(rs.getInt("redirect_type"));
        return url;
    }
}