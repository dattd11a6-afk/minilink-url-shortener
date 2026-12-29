package com.minilink.repository;

import com.minilink.config.DatabaseConfig;
import com.minilink.model.ClickEvent;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class ClickRepository {
    public void save(ClickEvent event) throws SQLException {
        String sql = "INSERT INTO click_events (url_id, referer, user_agent, ip_hash) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, event.urlId());
            ps.setString(2, event.referer());
            ps.setString(3, event.userAgent());
            ps.setString(4, event.ipHash());
            ps.executeUpdate();
        }
    }
}