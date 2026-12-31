USE minilink_db;

CREATE TABLE IF NOT EXISTS tags (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    color VARCHAR(7) NOT NULL DEFAULT '#4f46e5',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_tags_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS url_tags (
    url_id BIGINT NOT NULL,
    tag_id BIGINT NOT NULL,
    PRIMARY KEY (url_id, tag_id),
    KEY idx_url_tags_tag_id (tag_id),
    CONSTRAINT fk_url_tags_url FOREIGN KEY (url_id) REFERENCES urls(id) ON DELETE CASCADE,
    CONSTRAINT fk_url_tags_tag FOREIGN KEY (tag_id) REFERENCES tags(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Rollback khi cần:
-- DROP TABLE IF EXISTS url_tags;
-- DROP TABLE IF EXISTS tags;url_tagsurl_tags