package com.minilink.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;

public final class DatabaseConfig {
    private static final Logger logger = LoggerFactory.getLogger(DatabaseConfig.class);
    private static volatile HikariDataSource dataSource;

    private DatabaseConfig() {
    }

    public static synchronized void init() {
        if (dataSource != null && !dataSource.isClosed()) {
            return;
        }

        String host = env("DB_HOST", "localhost");
        String port = env("DB_PORT", "3306");
        String dbName = env("DB_NAME", "minilink_db");
        String username = env("DB_USER", "root");
        String password = env("DB_PASSWORD", "");
        boolean useSsl = Boolean.parseBoolean(env("DB_USE_SSL", "false"));

        String sslParams = useSsl
                ? "sslMode=REQUIRED"
                : "useSSL=false&allowPublicKeyRetrieval=true";

        String jdbcUrl = String.format(
                "jdbc:mysql://%s:%s/%s?%s&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8",
                host, port, dbName, sslParams
        );

        HikariConfig config = new HikariConfig();
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(10_000);
        // Ép session MySQL về +07:00 để CURDATE()/NOW()/HOUR() khớp Java
        config.setConnectionInitSql("SET time_zone = '+07:00'");
        config.setPoolName("minilink-hikari-pool");

        dataSource = new HikariDataSource(config);
        logger.info("HikariCP initialized for {}:{} db={} ssl={}", host, port, dbName, useSsl);
    }

    public static Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            init();
        }
        return dataSource.getConnection();
    }

    public static synchronized void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            logger.info("HikariCP closed");
        }
    }

    private static String env(String key, String defaultValue) {
        String value = System.getenv(key);
        return (value == null || value.isBlank()) ? defaultValue : value.trim();
    }
}