-- ==========================================================================
--  IDENTIX - notification inbox migration (additive, safe to re-run)
--  Run this against an EXISTING citizen_management database.
--  It never drops, truncates, deletes or alters existing objects/data.
-- ==========================================================================
USE citizen_management;

CREATE TABLE IF NOT EXISTS notifications (
    notification_id    INT AUTO_INCREMENT PRIMARY KEY,
    citizen_id         INT NOT NULL,
    complaint_id       INT NULL,
    notification_type  ENUM('REGISTRATION',
                            'COMPLAINT_SUBMITTED',
                            'STATUS_CHANGED',
                            'RESOLVED',
                            'REJECTED') NOT NULL,
    title              VARCHAR(150) NOT NULL,
    message            TEXT NOT NULL,
    is_read            TINYINT(1) NOT NULL DEFAULT 0,
    created_at         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    INDEX idx_notif_citizen   (citizen_id, is_read, created_at),
    INDEX idx_notif_complaint (complaint_id),

    FOREIGN KEY (citizen_id) REFERENCES citizens(id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    FOREIGN KEY (complaint_id) REFERENCES complaints(id)
        ON DELETE RESTRICT 
        ON UPDATE CASCADE
);
