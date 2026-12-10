-- ==========================================================================
--  IDENTIX - complaint attachment metadata migration (additive, safe to re-run)
--
--  Run this AFTER database_setup.sql and notifications.sql.
--  It never drops, truncates, deletes or alters existing objects/data.
--
--  The media files themselves are stored on disk under
--      uploads/<tracking id>/attachment_NN.<ext>
--  Only metadata and the relative file path are stored in MySQL.
--  No image/video binary data is stored in the database.
-- ==========================================================================
USE citizen_management;

CREATE TABLE IF NOT EXISTS complaint_attachments (
    attachment_id INT AUTO_INCREMENT PRIMARY KEY,
    complaint_id  INT           NOT NULL,
    file_name     VARCHAR(255)  NOT NULL,   -- original filename, shown to users
    file_path     VARCHAR(500)  NOT NULL,   -- relative, e.g. uploads/CMP-2026-000021/attachment_01.jpg
    file_type     ENUM('IMAGE','VIDEO') NOT NULL,
    file_size     BIGINT        NOT NULL,   -- size in bytes
    uploaded_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    UNIQUE KEY uq_attachment_path (file_path),
    INDEX idx_attachment_complaint (complaint_id),

    CONSTRAINT chk_attachment_size CHECK (file_size > 0),
    CONSTRAINT fk_attachment_complaint FOREIGN KEY (complaint_id)
        REFERENCES complaints(id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
