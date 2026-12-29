CREATE DATABASE IF NOT EXISTS minilink_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE minilink_db;

CREATE TABLE IF NOT EXISTS urls (
    id BIGINT NOT NULL AUTO_INCREMENT,
    short_code VARCHAR(20) NULL,
    original_url TEXT NOT NULL,
    title VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at DATETIME NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    redirect_type SMALLINT NOT NULL DEFAULT 302,
    PRIMARY KEY (id),
    UNIQUE KEY uk_urls_short_code (short_code),
    CONSTRAINT chk_redirect_type CHECK (redirect_type IN (301, 302))
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS click_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    url_id BIGINT NOT NULL,
    clicked_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    referer VARCHAR(2048) NULL,
    user_agent TEXT NULL,
    ip_hash VARCHAR(64) NULL,
    PRIMARY KEY (id),
    KEY idx_click_events_url_clicked (url_id, clicked_at),
    KEY idx_click_events_clicked_at (clicked_at),
    CONSTRAINT fk_click_events_url
        FOREIGN KEY (url_id) REFERENCES urls (id)
        ON DELETE CASCADE
) ENGINE=InnoDB;