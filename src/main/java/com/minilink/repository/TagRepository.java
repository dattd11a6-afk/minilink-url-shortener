package com.minilink.repository;

import com.minilink.config.DatabaseConfig;
import com.minilink.model.Tag;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class TagRepository {

    public List<Tag> listAll() throws SQLException {
        String sql = """
                SELECT t.id, t.name, t.color,
                       COUNT(u.id) AS url_count
                FROM tags t
                LEFT JOIN url_tags ut ON ut.tag_id = t.id
                LEFT JOIN urls u ON u.id = ut.url_id AND u.deleted_at IS NULL
                GROUP BY t.id, t.name, t.color
                ORDER BY t.name ASC
                """;
        List<Tag> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Tag(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getString("color"),
                        rs.getLong("url_count")
                ));
            }
        }
        return list;
    }

    public Tag create(String name, String color) throws SQLException {
        String sql = "INSERT INTO tags (name, color) VALUES (?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, color);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return new Tag(keys.getLong(1), name, color, 0);
            }
        }
    }

    public boolean delete(long id) throws SQLException {
        String sql = "DELETE FROM tags WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    public List<Long> getTagIdsForUrl(String shortCode) throws SQLException {
        String sql = """
                SELECT ut.tag_id
                FROM url_tags ut
                INNER JOIN urls u ON u.id = ut.url_id
                WHERE u.short_code = ?
                """;
        List<Long> ids = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, shortCode);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getLong(1));
            }
        }
        return ids;
    }

    public boolean replaceTagsForUrl(String shortCode, List<Long> tagIds) throws SQLException {
        String findSql = "SELECT id FROM urls WHERE short_code = ?";
        String delSql = "DELETE FROM url_tags WHERE url_id = ?";
        String insSql = "INSERT IGNORE INTO url_tags (url_id, tag_id) VALUES (?, ?)";

        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Long urlId = null;
                try (PreparedStatement ps = conn.prepareStatement(findSql)) {
                    ps.setString(1, shortCode);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) urlId = rs.getLong(1);
                    }
                }
                if (urlId == null) {
                    conn.rollback();
                    return false;
                }
                try (PreparedStatement ps = conn.prepareStatement(delSql)) {
                    ps.setLong(1, urlId);
                    ps.executeUpdate();
                }
                if (tagIds != null && !tagIds.isEmpty()) {
                    try (PreparedStatement ps = conn.prepareStatement(insSql)) {
                        for (Long tid : tagIds) {
                            ps.setLong(1, urlId);
                            ps.setLong(2, tid);
                            ps.addBatch();
                        }
                        ps.executeBatch();
                    }
                }
                conn.commit();
                return true;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }
}