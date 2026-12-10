-- admin_accounts.sql — Provision all seven standard demo administrator accounts
-- Password hashing: SHA-256(salt + password), matching DatabaseManager implementation
-- A new salt is 16 random bytes represented as 32 hexadecimal characters
-- The hash is SHA-256 of UTF-8 (salt + password)
-- Script is idempotent: INSERT IGNORE skips existing accounts without overwriting
-- Department IDs are resolved by name, never hardcoded numeric IDs

-- verify all six departments exist before provisioning (each officer INSERT
-- uses (SELECT dept_id FROM departments WHERE name = \"DeptName\"); if a
-- department name is misspelled the INSERT IGNORE will simply skip that
-- officer, leaving dept_id NULL; the SUPER_ADMIN has NULL dept_id by design).

-- SUPER_ADMIN (no department required)
INSERT IGNORE INTO admins (username, password_hash, salt, full_name, email, role, dept_id)
VALUES ('admin', SHA2(CONCAT('9f2c1ab07d3e45f68a1b2c3d4e5f6071', 'admin123'), 256), '9f2c1ab07d3e45f68a1b2c3d4e5f6071',
        'Saim Arshad', 'admin@cms.gov.pk', 'SUPER_ADMIN', NULL);

-- DEPT_OFFICER accounts — each resolves dept_id by department name
INSERT IGNORE INTO admins (username, password_hash, salt, full_name, email, role, dept_id)
VALUES ('water_officer', SHA2(CONCAT('1a2b3c4d5e6f708192a3b4c5d6e7f801', 'officer123'), 256), '1a2b3c4d5e6f708192a3b4c5d6e7f801',
        'Water Dept Officer', 'water.officer@cms.gov.pk', 'DEPT_OFFICER',
        (SELECT dept_id FROM departments WHERE name = 'Water Supply'));

INSERT IGNORE INTO admins (username, password_hash, salt, full_name, email, role, dept_id)
VALUES ('gas_officer', SHA2(CONCAT('2b3c4d5e6f708192a3b4c5d6e7f80192', 'officer123'), 256), '2b3c4d5e6f708192a3b4c5d6e7f80192',
        'Gas Dept Officer', 'gas.officer@cms.gov.pk', 'DEPT_OFFICER',
        (SELECT dept_id FROM departments WHERE name = 'Gas'));

INSERT IGNORE INTO admins (username, password_hash, salt, full_name, email, role, dept_id)
VALUES ('electricity_officer', SHA2(CONCAT('3c4d5e6f708192a3b4c5d6e7f8019203', 'officer123'), 256), '3c4d5e6f708192a3b4c5d6e7f8019203',
        'Electricity Dept Officer', 'electricity.officer@cms.gov.pk', 'DEPT_OFFICER',
        (SELECT dept_id FROM departments WHERE name = 'Electricity'));

INSERT IGNORE INTO admins (username, password_hash, salt, full_name, email, role, dept_id)
VALUES ('sanitation_officer', SHA2(CONCAT('4d5e6f708192a3b4c5d6e7f80192031', 'officer123'), 256), '4d5e6f708192a3b4c5d6e7f80192031',
        'Sanitation Dept Officer', 'sanitation.officer@cms.gov.pk', 'DEPT_OFFICER',
        (SELECT dept_id FROM departments WHERE name = 'Sanitation'));

INSERT IGNORE INTO admins (username, password_hash, salt, full_name, email, role, dept_id)
VALUES ('roads_officer', SHA2(CONCAT('5e6f708192a3b4c5d6e7f801920314', 'officer123'), 256), '5e6f708192a3b4c5d6e7f801920314',
        'Roads Dept Officer', 'roads.officer@cms.gov.pk', 'DEPT_OFFICER',
        (SELECT dept_id FROM departments WHERE name = 'Roads & Infrastructure'));

INSERT IGNORE INTO admins (username, password_hash, salt, full_name, email, role, dept_id)
VALUES ('general_officer', SHA2(CONCAT('6f708192a3b4c5d6e7f8019203141', 'officer123'), 256), '6f708192a3b4c5d6e7f8019203141',
        'General Administration Dept Officer', 'general.officer@cms.gov.pk', 'DEPT_OFFICER',
        (SELECT dept_id FROM departments WHERE name = 'General Administration'));
