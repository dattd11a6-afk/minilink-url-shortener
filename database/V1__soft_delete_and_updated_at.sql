USE minilink_db;

ALTER TABLE urls
    ADD COLUMN updated_at DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP AFTER created_at,
    ADD COLUMN deleted_at DATETIME NULL AFTER is_active,
    ADD KEY idx_urls_deleted_at (deleted_at);

-- Rollback khi cần:
-- ALTER TABLE urls DROP INDEX idx_urls_deleted_at, DROP COLUMN deleted_at, DROP COLUMN updated_at;