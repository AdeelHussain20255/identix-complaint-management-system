-- ==========================================================================
--  IDENTIX - report queries for the viva (JOIN / GROUP BY / HAVING / subquery)
-- ==========================================================================
USE citizen_management;

-- Q1  Complaints per department and status                    (3-table JOIN + GROUP BY)
SELECT
    d.name AS department,
    c.status,
    COUNT(*) AS total
FROM complaints c
JOIN categories cat ON cat.category_id = c.category_id
JOIN departments d ON d.dept_id = cat.dept_id
GROUP BY d.name, c.status
ORDER BY d.name, c.status;


-- Q2  Average resolution time (hours) per department          (AVG + TIMESTAMPDIFF)
SELECT
    d.name AS department,
    COUNT(*) AS resolved_cases,
    ROUND(AVG(TIMESTAMPDIFF(HOUR, c.submitted_at, c.resolved_at)), 1) AS avg_hours
FROM complaints c
JOIN categories cat ON cat.category_id = c.category_id
JOIN departments d ON d.dept_id = cat.dept_id
WHERE c.status = 'Resolved'
GROUP BY d.name;

-- Q3  Citizens with 2 or more complaints                      (HAVING, uses the VIEW)
SELECT
    citizen_name,
    cnic,
    total_complaints,
    pending,
    resolved
FROM vw_citizen_complaint_summary
WHERE total_complaints >= 2
ORDER BY total_complaints DESC;

-- Q4  Complaints still open for more than 7 days              (date arithmetic)
SELECT
    tracking_id,
    subject,
    status,
    DATEDIFF(NOW(), submitted_at) AS days_open
FROM complaints
WHERE status IN ('Pending', 'In Progress')
AND submitted_at < NOW() - INTERVAL 7 DAY
ORDER BY days_open DESC;

-- Q5  Top categories by volume                                (GROUP BY + LIMIT)
SELECT
    cat.name AS category,
    COUNT(*) AS total
FROM complaints c
JOIN categories cat ON cat.category_id = c.category_id
GROUP BY cat.name
ORDER BY total DESC
LIMIT 5;

-- Q6  Citizens who have NEVER filed a complaint               (subquery / NOT EXISTS)
SELECT
    ci.id,
    CONCAT(ci.first_name, ' ', ci.last_name) AS citizen
FROM citizens ci
WHERE NOT EXISTS (
    SELECT 1
    FROM complaints c
    WHERE c.citizen_id = ci.id
);

-- Q7  Officer workload                                        (LEFT JOIN + GROUP BY)
SELECT
    a.full_name,
    a.role,
    COUNT(c.id) AS assigned_complaints
FROM admins a
LEFT JOIN complaints c ON c.assigned_admin_id = a.id
GROUP BY a.id, a.full_name, a.role;

-- Q8. Full audit trail of one complaint
-- Change complaint_id = 1 to view another complaint's history.
SELECT
    h.changed_at,
    h.old_status,
    h.new_status,
    COALESCE(a.full_name, 'Citizen / System') AS changed_by,
    h.remarks
FROM complaint_status_history h
LEFT JOIN admins a ON a.id = h.changed_by_admin_id
WHERE h.complaint_id = 1
ORDER BY h.history_id;

SELECT * FROM citizen_management.citizens;