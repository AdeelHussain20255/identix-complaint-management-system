-- ==========================================================================
--  OPTIONAL demo data for the viva.  Run AFTER database_setup.sql.
--  Citizen password for all demo citizens:  citizen123
--  (hash = SHA2(CONCAT(salt,'citizen123'),256), same scheme as the Java app)
-- ==========================================================================
USE citizen_management;

INSERT INTO citizens (cnic, first_name, last_name, gender, date_of_birth, email, phone,
                      address, city_id, password_hash, salt) VALUES
 ('4210112345671','Ayesha','Khan','Female','1995-03-14','ayesha@example.com','0300-1111111',
  'House 12, Gulshan Block 5', (SELECT city_id FROM cities WHERE name='Karachi'),
  SHA2(CONCAT('aa11bb22cc33dd44ee55ff6600778899','citizen123'),256),'aa11bb22cc33dd44ee55ff6600778899'),
 ('3520223456782','Bilal','Ahmed','Male','1990-07-02','bilal@example.com','0321-2222222',
  'Flat 4, Model Town', (SELECT city_id FROM cities WHERE name='Lahore'),
  SHA2(CONCAT('bb22cc33dd44ee55ff66007788990011','citizen123'),256),'bb22cc33dd44ee55ff66007788990011'),
 ('4130334567893','Fatima','Noor','Female','1988-11-23','fatima@example.com','0333-3333333',
  'Latifabad Unit 7', (SELECT city_id FROM cities WHERE name='Hyderabad'),
  SHA2(CONCAT('cc33dd44ee55ff6600778899001122aa','citizen123'),256),'cc33dd44ee55ff6600778899001122aa'),
 ('6110144567894','Usman','Tariq','Male','2000-01-30','usman@example.com','0345-4444444',
  'Sector G-10', (SELECT city_id FROM cities WHERE name='Islamabad'),
  SHA2(CONCAT('dd44ee55ff6600778899001122aabb33','citizen123'),256),'dd44ee55ff6600778899001122aabb33');

INSERT INTO complaints (tracking_id, citizen_id, category_id, subject, description, submitted_at) VALUES
 ('CMP-2026-000001',1,(SELECT category_id FROM categories WHERE name='No Water Supply'),
  'No water for 3 days','Water supply to Block 5 has been cut for three days.', NOW() - INTERVAL 9 DAY),
 ('CMP-2026-000002',1,(SELECT category_id FROM categories WHERE name='Garbage Not Collected'),
  'Garbage pile-up','Garbage not collected from our street for a week.', NOW() - INTERVAL 6 DAY),
 ('CMP-2026-000003',2,(SELECT category_id FROM categories WHERE name='Low Gas Pressure'),
  'Very low gas pressure','Gas pressure is too low to cook in the mornings.', NOW() - INTERVAL 8 DAY),
 ('CMP-2026-000004',2,(SELECT category_id FROM categories WHERE name='Potholes / Broken Road'),
  'Big pothole on main road','A large pothole near Model Town Park is causing accidents.', NOW() - INTERVAL 5 DAY),
 ('CMP-2026-000005',3,(SELECT category_id FROM categories WHERE name='Power Outage'),
  'Daily 6-hour load-shedding','Power goes out every day from 2 PM to 8 PM.', NOW() - INTERVAL 4 DAY),
 ('CMP-2026-000006',3,(SELECT category_id FROM categories WHERE name='Water Leakage'),
  'Main pipe leaking','Water is leaking from the main pipe near the school.', NOW() - INTERVAL 3 DAY),
 ('CMP-2026-000007',4,(SELECT category_id FROM categories WHERE name='Street Light Not Working'),
  'Dark street','Street lights in G-10/2 have been off for two weeks.', NOW() - INTERVAL 2 DAY),
 ('CMP-2026-000008',1,(SELECT category_id FROM categories WHERE name='Gas Billing Issue'),
  'Inflated gas bill','My gas bill is 4x the usual amount.', NOW() - INTERVAL 1 DAY);

-- Simulate officers working on complaints (the trigger writes the history rows)
SET @current_admin_id = 2;   -- water_officer
UPDATE complaints SET status='In Progress', assigned_admin_id=2, admin_remarks='Team dispatched' WHERE id=1;
UPDATE complaints SET status='Resolved',    assigned_admin_id=2, admin_remarks='Valve repaired, supply restored' WHERE id=1;
UPDATE complaints SET status='In Progress', assigned_admin_id=2, admin_remarks='Inspecting pipe' WHERE id=6;
SET @current_admin_id = 3;   -- gas_officer
UPDATE complaints SET status='In Progress', assigned_admin_id=3, admin_remarks='Pressure test scheduled' WHERE id=3;
SET @current_admin_id = 1;   -- super admin
UPDATE complaints SET status='Rejected', assigned_admin_id=1, admin_remarks='Duplicate of an existing complaint' WHERE id=2;
SET @current_admin_id = NULL;

SELECT 'Sample data loaded.' AS Message;
