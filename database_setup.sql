-- ==========================================================================
--  IDENTIX  -  Citizen Complaint Management System   (CS-2104 Database Systems)
--  MySQL 8.0.16+  |  Run the WHOLE script in MySQL Workbench via (Ctrl+Shift+Enter)
--
--  !!  WARNING: this script DROPS and re-creates the `citizen_management`
--
--  Core tables (6) ........ citizens, admins, departments, categories,
--                           complaints, complaint_status_history
--  Lookup tables (2) ...... provinces, cities   (removes city->province
--                           transitive dependency => 3NF)
--  Views (2) .............. vw_citizen_complaint_summary, vw_complaint_details
--  Triggers (5) ........... status logging, immutable audit log, resolved_at
-- ==========================================================================

CREATE DATABASE citizen_management
-- Defines the character encoding and rules for comparing and sorting text.
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
    
    
USE citizen_management;

-- --------------------------------------------------------------------------
--  1. LOOKUP: provinces / cities       (province -1:N- city && city -1:N- citizen)
-- --------------------------------------------------------------------------

CREATE TABLE provinces (
    province_id  INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    name         VARCHAR(50) NOT NULL UNIQUE
);

CREATE TABLE cities (
    city_id      INT AUTO_INCREMENT PRIMARY KEY,
    name         VARCHAR(60)  NOT NULL,
    province_id  INT UNSIGNED NOT NULL,
    UNIQUE (name, province_id),
    FOREIGN KEY (province_id) REFERENCES provinces(province_id)
        ON DELETE RESTRICT
);

-- --------------------------------------------------------------------------
--  2. departments  (government bodies that resolve complaints)
-- --------------------------------------------------------------------------

CREATE TABLE departments (
    dept_id        INT AUTO_INCREMENT PRIMARY KEY,
    name           VARCHAR(80)  NOT NULL UNIQUE,
    description    VARCHAR(255),
    contact_email  VARCHAR(100)
);

-- --------------------------------------------------------------------------
--  3. categories   (each category belongs to exactly ONE department)
-- --------------------------------------------------------------------------

CREATE TABLE categories (
    category_id  INT AUTO_INCREMENT PRIMARY KEY,
    name         VARCHAR(80) NOT NULL UNIQUE,
    dept_id      INT NOT NULL,
	FOREIGN KEY (dept_id) REFERENCES departments(dept_id)
        ON DELETE RESTRICT
);

-- --------------------------------------------------------------------------
--  4. admins   (SUPER_ADMIN sees everything; DEPT_OFFICER only own department)
--     password_hash = SHA-256( salt || password ),  salt = 32 hex chars
-- --------------------------------------------------------------------------

CREATE TABLE admins (
    id				 INT AUTO_INCREMENT PRIMARY KEY,
    username	 	VARCHAR(50) NOT NULL UNIQUE,
    password_hash 	CHAR(64) NOT NULL,
    salt 			CHAR(32) NOT NULL,
    full_name 		VARCHAR(100) NOT NULL,
    email 			VARCHAR(100) NOT NULL UNIQUE,
    role           ENUM('SUPER_ADMIN','DEPT_OFFICER') NOT NULL DEFAULT 'DEPT_OFFICER',
    dept_id        INT NULL,
    is_active      TINYINT(1)   NOT NULL DEFAULT 1,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (dept_id) REFERENCES departments(dept_id),
    CHECK (role = 'SUPER_ADMIN' OR dept_id IS NOT NULL)
    -- No ON DELETE/UPDATE actions because dept_id is used in the CHECK constraint.
);

-- --------------------------------------------------------------------------
--  5. citizens   (is_active: 1 = Active, 0 = Inactive (soft delete; record is preserved))
-- --------------------------------------------------------------------------

CREATE TABLE citizens (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    cnic            CHAR(13)     NOT NULL UNIQUE,                 -- 13 digits, no dashes
    first_name      VARCHAR(50)  NOT NULL,
    last_name       VARCHAR(50)  NOT NULL,
    gender          ENUM('Male','Female','Other') NOT NULL,
    date_of_birth   DATE,
    email           VARCHAR(100) NOT NULL UNIQUE,
    phone           VARCHAR(20),
    address         VARCHAR(255),
    city_id         INT NULL,
    password_hash   CHAR(64)     NOT NULL,
    salt            CHAR(32)     NOT NULL,
    is_active       TINYINT(1)   NOT NULL DEFAULT 1,
    registered_date DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (cnic REGEXP '^[0-9]{13}$'),
	FOREIGN KEY (city_id) REFERENCES cities(city_id)
        ON UPDATE CASCADE
);

CREATE INDEX idx_citizens_name ON citizens(last_name, first_name);
CREATE INDEX idx_citizens_city ON citizens(city_id);

-- --------------------------------------------------------------------------
--  6. complaints
--     * Department is obtained through categories, so storing dept_id here
--       would duplicate data and violate 3NF.
--     * Each complaint must belong to an existing citizen and category.
--     * assigned_admin_id is optional (NULL = not assigned).
--     * ON DELETE RESTRICT prevents deleting citizens, categories, or admins
--       while they are referenced by complaints.
--     * ON UPDATE CASCADE automatically updates related IDs if they change.
--     * Citizens with complaints are deactivated using is_active instead
--       of being physically deleted.
-- --------------------------------------------------------------------------

CREATE TABLE complaints (
    id                INT AUTO_INCREMENT PRIMARY KEY,
    tracking_id       VARCHAR(20) NOT NULL UNIQUE,                -- CMP-2026-000001
    citizen_id        INT NOT NULL,
    category_id       INT NOT NULL,
    subject           VARCHAR(150) NOT NULL,
    description       TEXT NOT NULL,
    status            ENUM('Pending','In Progress','Resolved','Rejected')
                      NOT NULL DEFAULT 'Pending',
    assigned_admin_id INT NULL,
    admin_remarks     TEXT,
    submitted_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                      ON UPDATE CURRENT_TIMESTAMP,
    resolved_at       DATETIME NULL,
    

    FOREIGN KEY (citizen_id) REFERENCES citizens(id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,

    FOREIGN KEY (category_id) REFERENCES categories(category_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,

    FOREIGN KEY (assigned_admin_id) REFERENCES admins(id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

CREATE INDEX idx_complaints_citizen   ON complaints(citizen_id);
CREATE INDEX idx_complaints_cat_stat  ON complaints(category_id, status);
CREATE INDEX idx_complaints_status    ON complaints(status);
CREATE INDEX idx_complaints_submitted ON complaints(submitted_at);


-- --------------------------------------------------------------------------
--  7. complaint_status_history   (append-only audit log)
-- --------------------------------------------------------------------------
CREATE TABLE complaint_status_history (
    history_id           INT AUTO_INCREMENT PRIMARY KEY,
    complaint_id         INT NOT NULL,
    old_status           VARCHAR(20) NULL,                 -- NULL = first entry
    new_status           VARCHAR(20) NOT NULL,
    changed_by_admin_id  INT NULL,                         -- NULL = citizen/system
    remarks              TEXT,
    changed_at           DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    FOREIGN KEY (complaint_id) REFERENCES complaints(id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,

    FOREIGN KEY (changed_by_admin_id) REFERENCES admins(id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
);

CREATE INDEX idx_hist_complaint ON complaint_status_history(complaint_id, changed_at);

-- ==========================================================================
--  TRIGGERS
-- ==========================================================================
DELIMITER //

-- T1: Record the initial status ("Pending") when a complaint is submitted
CREATE TRIGGER trg_complaint_after_insert
AFTER INSERT ON complaints
FOR EACH ROW
BEGIN
    INSERT INTO complaint_status_history
        (complaint_id, old_status, new_status, changed_by_admin_id, remarks)
    VALUES (NEW.id, NULL, NEW.status, NULL, 'Complaint submitted');
END//


-- T2: keep resolved_at consistent with status
CREATE TRIGGER trg_complaint_before_update
BEFORE UPDATE ON complaints
FOR EACH ROW
BEGIN
    IF NEW.status = 'Resolved' AND OLD.status <> 'Resolved' THEN
        SET NEW.resolved_at = NOW();
    ELSEIF NEW.status <> 'Resolved' THEN
        SET NEW.resolved_at = NULL;
    END IF;
END//

-- T3: AUTO-LOG every status change (the admin id is passed by the application
--     through the session variable @current_admin_id)
CREATE TRIGGER trg_complaint_after_update
AFTER UPDATE ON complaints
FOR EACH ROW
BEGIN
    IF OLD.status <> NEW.status THEN
        INSERT INTO complaint_status_history
            (complaint_id, old_status, new_status, changed_by_admin_id, remarks)
        VALUES (NEW.id, OLD.status, NEW.status, @current_admin_id, NEW.admin_remarks);
    END IF;
END//

-- T4 + T5: audit log is immutable (no UPDATE, no DELETE)
CREATE TRIGGER trg_history_block_update
BEFORE UPDATE ON complaint_status_history
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'complaint_status_history is append-only: UPDATE not allowed';
END//

CREATE TRIGGER trg_history_block_delete
BEFORE DELETE ON complaint_status_history
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'complaint_status_history is append-only: DELETE not allowed';
END//

DELIMITER ;

-- ==========================================================================
--  VIEWS
-- ==========================================================================

-- Complaint counts per citizen  (JOIN + GROUP BY + aggregates)

CREATE OR REPLACE VIEW vw_citizen_complaint_summary AS
SELECT  ci.id AS citizen_id,
        ci.cnic,

        CONCAT(ci.first_name, ' ', ci.last_name)      AS citizen_name,
        COUNT(c.id)                                   AS total_complaints,
        COALESCE(SUM(c.status = 'Pending'),     0)    AS pending,
        COALESCE(SUM(c.status = 'In Progress'), 0)    AS in_progress,
        COALESCE(SUM(c.status = 'Resolved'),    0)    AS resolved,
        COALESCE(SUM(c.status = 'Rejected'),    0)    AS rejected,
        MAX(c.submitted_at)                           AS last_complaint_at

FROM    citizens ci
LEFT JOIN complaints c ON c.citizen_id = ci.id
GROUP BY ci.id, ci.cnic, ci.first_name, ci.last_name;

-- Flattened complaint view used by the Java DAO (4-table JOIN): Display complete complaint details with related information

CREATE OR REPLACE VIEW vw_complaint_details AS
SELECT  
	c.id,
    c.tracking_id,
    c.citizen_id,
	CONCAT(ci.first_name, ' ', ci.last_name) AS citizen_name,
	ci.cnic,
	c.category_id,
    cat.name AS category_name,
	d.dept_id,
    d.name AS department_name,
	c.subject,
    c.description,
    c.status,
	c.assigned_admin_id,
    a.full_name AS assigned_admin_name,
	c.admin_remarks,
    c.submitted_at,
    c.updated_at,
    c.resolved_at
    
FROM    complaints c
JOIN    citizens   ci  ON ci.id  = c.citizen_id
JOIN    categories cat ON cat.category_id = c.category_id
JOIN    departments d  ON d.dept_id = cat.dept_id
LEFT JOIN admins   a   ON a.id   = c.assigned_admin_id;

-- ==========================================================================
--  SEED DATA
-- ==========================================================================

-- Insert provinces
INSERT INTO provinces (name) VALUES
    ('Punjab'),
    ('Sindh'),
    ('KPK'),
    ('Balochistan'),
    ('Gilgit-Baltistan'),
    ('AJK'),
    ('Federal');

-- Insert cities and assign them to their respective provinces
INSERT INTO cities (name, province_id)
SELECT city_list.city, provinces.province_id
FROM (
    SELECT 'Karachi' AS city, 'Sindh' AS province
    UNION ALL SELECT 'Hyderabad', 'Sindh'
    UNION ALL SELECT 'Sukkur', 'Sindh'
    UNION ALL SELECT 'Larkana', 'Sindh'
    UNION ALL SELECT 'Mirpur Khas', 'Sindh'
    UNION ALL SELECT 'Nawabshah', 'Sindh'
    UNION ALL SELECT 'Lahore', 'Punjab'
    UNION ALL SELECT 'Faisalabad', 'Punjab'
    UNION ALL SELECT 'Rawalpindi', 'Punjab'
    UNION ALL SELECT 'Multan', 'Punjab'
    UNION ALL SELECT 'Gujranwala', 'Punjab'
    UNION ALL SELECT 'Sialkot', 'Punjab'
    UNION ALL SELECT 'Bahawalpur', 'Punjab'
    UNION ALL SELECT 'Sargodha', 'Punjab'
    UNION ALL SELECT 'Gujrat', 'Punjab'
    UNION ALL SELECT 'Peshawar', 'KPK'
    UNION ALL SELECT 'Mardan', 'KPK'
    UNION ALL SELECT 'Abbottabad', 'KPK'
    UNION ALL SELECT 'Swat', 'KPK'
    UNION ALL SELECT 'Kohat', 'KPK'
    UNION ALL SELECT 'Quetta', 'Balochistan'
    UNION ALL SELECT 'Gwadar', 'Balochistan'
    UNION ALL SELECT 'Turbat', 'Balochistan'
    UNION ALL SELECT 'Gilgit', 'Gilgit-Baltistan'
    UNION ALL SELECT 'Skardu', 'Gilgit-Baltistan'
    UNION ALL SELECT 'Muzaffarabad', 'AJK'
    UNION ALL SELECT 'Mirpur', 'AJK'
    UNION ALL SELECT 'Islamabad', 'Federal'
) AS city_list
JOIN provinces ON provinces.name = city_list.province;

-- Insert departments
INSERT INTO departments (name, description, contact_email) VALUES
    ('Water Supply', 'Water supply, leakage and quality', 'water@cms.gov.pk'),
    ('Gas', 'Gas supply, pressure and leakage', 'gas@cms.gov.pk'),
    ('Electricity', 'Power outage, voltage and billing', 'electricity@cms.gov.pk'),
    ('Sanitation', 'Garbage collection and sewerage', 'sanitation@cms.gov.pk'),
    ('Roads & Infrastructure', 'Roads, street lights and footpaths', 'roads@cms.gov.pk'),
    ('General Administration', 'Anything not covered by other departments', 'general@cms.gov.pk');

-- Insert categories and assign them to their respective departments
INSERT INTO categories (name, dept_id)
SELECT category_list.category, departments.dept_id
FROM (
    SELECT 'No Water Supply' AS category, 'Water Supply' AS department
    UNION ALL SELECT 'Water Leakage', 'Water Supply'
    UNION ALL SELECT 'Contaminated Water', 'Water Supply'
    UNION ALL SELECT 'Gas Leakage', 'Gas'
    UNION ALL SELECT 'Low Gas Pressure', 'Gas'
    UNION ALL SELECT 'Gas Billing Issue', 'Gas'
    UNION ALL SELECT 'Power Outage', 'Electricity'
    UNION ALL SELECT 'Voltage Fluctuation', 'Electricity'
    UNION ALL SELECT 'Wrong Electricity Bill', 'Electricity'
    UNION ALL SELECT 'Garbage Not Collected', 'Sanitation'
    UNION ALL SELECT 'Sewage Overflow', 'Sanitation'
    UNION ALL SELECT 'Open Manhole', 'Sanitation'
    UNION ALL SELECT 'Potholes / Broken Road', 'Roads & Infrastructure'
    UNION ALL SELECT 'Street Light Not Working', 'Roads & Infrastructure'
    UNION ALL SELECT 'Other / General', 'General Administration'
) AS category_list
JOIN departments ON departments.name = category_list.department;

-- Create default admin accounts
-- Password hash = SHA-256(salt + password)

-- Default login credentials:
-- admin / admin123 (Super Admin)
-- water_officer / officer123 (Water Supply)
-- gas_officer / officer123 (Gas)
-- roads_officer / officer123 (Roads & Infrastructure)

INSERT INTO admins (username, password_hash, salt, full_name, email, role, dept_id)
VALUES
    (
        'admin',
        SHA2(CONCAT('9f2c1ab07d3e45f68a1b2c3d4e5f6071', 'admin123'), 256),
        '9f2c1ab07d3e45f68a1b2c3d4e5f6071',
        'Saim Arshad',
        'admin@cms.gov.pk',
        'SUPER_ADMIN',
        NULL
    ),
    (
        'water_officer',
        SHA2(CONCAT('1a2b3c4d5e6f708192a3b4c5d6e7f801', 'officer123'), 256),
        '1a2b3c4d5e6f708192a3b4c5d6e7f801',
        'Water Dept Officer',
        'water.officer@cms.gov.pk',
        'DEPT_OFFICER',
        (SELECT dept_id FROM departments WHERE name = 'Water Supply')
    ),
    (
        'gas_officer',
        SHA2(CONCAT('2b3c4d5e6f708192a3b4c5d6e7f80192', 'officer123'), 256),
        '2b3c4d5e6f708192a3b4c5d6e7f80192',
        'Gas Dept Officer',
        'gas.officer@cms.gov.pk',
        'DEPT_OFFICER',
        (SELECT dept_id FROM departments WHERE name = 'Gas')
    ),
    (
        'roads_officer',
        SHA2(CONCAT('3c4d5e6f708192a3b4c5d6e7f8019203', 'officer123'), 256),
        '3c4d5e6f708192a3b4c5d6e7f8019203',
        'Roads Dept Officer',
        'roads.officer@cms.gov.pk',
        'DEPT_OFFICER',
        (SELECT dept_id FROM departments WHERE name = 'Roads & Infrastructure')
    );


SELECT 'IDENTIX database created successfully!' AS Message;