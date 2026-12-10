package citizen.dao;

import citizen.model.Admin;
import citizen.model.Complaint;
import citizen.model.ComplaintAttachment;
import citizen.model.Notification;
import citizen.model.StatusHistory;
import citizen.util.AttachmentService;
import citizen.util.DatabaseManager;
import citizen.util.EmailService;

import java.io.File;
import java.io.IOException;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class ComplaintDAO {

    public static final List<String> STATUSES =
        Collections.unmodifiableList(Arrays.asList("Pending", "In Progress", "Resolved", "Rejected"));

    /** Flattened 4-table JOIN defined once in the database (vw_complaint_details). */
    private static final String VIEW_SELECT = "SELECT * FROM vw_complaint_details ";

    // ══ SUBMIT (transaction) ══════════════════════════════════════════════════
    /**
     * Inserts the complaint and builds its tracking ID from the AUTO_INCREMENT
     * primary key:  CMP-<year>-<id padded to 6 digits>  e.g. CMP-2026-000042.
     * Unlike COUNT(*)+1 this is unique even with concurrent users or deleted rows.
     * Insert + tracking-ID update run in ONE transaction.
     * (The AFTER INSERT trigger writes the first 'Pending' history row.)
     */
    public String submitComplaint(Complaint c) throws SQLException {
        return submitComplaint(c, Collections.<File>emptyList());
    }

    /**
     * Same submission flow as {@link #submitComplaint(Complaint)}, optionally
     * copying media files into uploads/&lt;tracking id&gt;/ and inserting their
     * metadata inside the same transaction.
     *
     * Order: complaint insert -> final tracking id -> copy files -> insert
     * attachment rows -> notification -> commit. Any failure before the commit
     * is attempted rolls back and removes only the files this submission
     * copied. If commit() itself throws, the database outcome is unknown, so
     * the copied files are preserved and the original exception is propagated.
     */
    public String submitComplaint(Complaint c, List<File> attachments) throws SQLException {
        List<File> files = attachments == null ? Collections.<File>emptyList() : attachments;
        Connection con = DatabaseManager.getConnection();
        boolean oldAuto = con.getAutoCommit();
        con.setAutoCommit(false);
        String tid = null;
        List<ComplaintAttachment> saved = null;
        boolean commitAttempted = false;
        try {
            String tempId = "TMP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            int newId;
            String ins = "INSERT INTO complaints (tracking_id,citizen_id,category_id,subject,description,status) " +
                         "VALUES (?,?,?,?,?,'Pending')";
            try (PreparedStatement ps = con.prepareStatement(ins, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, tempId);
                ps.setInt   (2, c.getCitizenId());
                ps.setInt   (3, c.getCategoryId());
                ps.setString(4, c.getSubject());
                ps.setString(5, c.getDescription());
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("No generated key returned.");
                    newId = keys.getInt(1);
                }
            }
            tid = String.format("CMP-%d-%06d", LocalDate.now().getYear(), newId);
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE complaints SET tracking_id=? WHERE id=?")) {
                ps.setString(1, tid);
                ps.setInt   (2, newId);
                ps.executeUpdate();
            }
            if (!files.isEmpty()) {
                try {
                    saved = AttachmentService.copyIntoComplaintFolder(files, tid);
                } catch (IOException io) {
                    throw new SQLException("Could not save attachments: " + io.getMessage(), io);
                }
                AttachmentDAO.insertBatch(con, newId, saved);
            }
            NotificationDAO.insert(con, c.getCitizenId(), newId,
                Notification.COMPLAINT_SUBMITTED,
                "Complaint submitted",
                "Your complaint " + tid + " has been submitted and is now Pending.");
            // Gather email context inside the transaction so the shared
            // connection is never reused from the background mail thread.
            String citizenEmail = null, citizenName = null;
            String categoryName = null, departmentName = null;
            List<String> alertEmails = Collections.emptyList();
            try {
                citizenEmail = new CitizenDAO().getEmailById(c.getCitizenId());
                String ctx = "SELECT CONCAT(ci.first_name,' ',ci.last_name) AS citizen_name, " +
                             "cat.name AS category_name, cat.dept_id, d.name AS department_name " +
                             "FROM complaints c " +
                             "JOIN citizens ci   ON ci.id  = c.citizen_id " +
                             "JOIN categories cat ON cat.category_id = c.category_id " +
                             "JOIN departments d  ON d.dept_id = cat.dept_id " +
                             "WHERE c.id=?";
                try (PreparedStatement ps = con.prepareStatement(ctx)) {
                    ps.setInt(1, newId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            citizenName   = rs.getString("citizen_name");
                            categoryName  = rs.getString("category_name");
                            departmentName = rs.getString("department_name");
                            alertEmails = new AdminDAO().getAlertRecipients(con, rs.getInt("dept_id"));
                        }
                    }
                }
            } catch (SQLException ignore) {
                // Email context is best-effort; the complaint must still commit.
            }
            commitAttempted = true;
            con.commit();
            // After commit: asynchronous, failure-isolated email delivery.
            EmailService.sendSubmissionConfirmation(citizenEmail, citizenName,
                tid, c.getSubject(), categoryName, departmentName);
            for (String email : alertEmails) {
                EmailService.sendAdminNewComplaint(email, tid, c.getSubject(),
                    categoryName, departmentName, citizenName);
            }
            return tid;
        } catch (SQLException ex) {
            try {
                con.rollback();
            } catch (SQLException rollbackEx) {
                ex.addSuppressed(rollbackEx);
            }
            // Before commit: remove exactly the files this submission copied.
            // After a commit() that threw, the outcome is unknown, so keep the
            // files rather than risk deleting data a committed row references.
            if (!commitAttempted && saved != null && !saved.isEmpty()) {
                AttachmentService.deleteCopiedAttachments(tid, saved);
            }
            throw ex;
        } finally {
            con.setAutoCommit(oldAuto);
        }
    }

    // ══ READS ═════════════════════════════════════════════════════════════════
    /** Admin view. SUPER_ADMIN sees everything, DEPT_OFFICER only own department. */
    public List<Complaint> getAllComplaints(Admin admin) throws SQLException {
        return getComplaints(admin, null);
    }

    public List<Complaint> getComplaintsByStatus(Admin admin, String status) throws SQLException {
        return getComplaints(admin, status);
    }

    private List<Complaint> getComplaints(Admin admin, String status) throws SQLException {
        StringBuilder sql = new StringBuilder(VIEW_SELECT).append("WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (admin != null && !admin.isSuperAdmin()) { sql.append("AND dept_id=? "); params.add(admin.getDeptId()); }
        if (status != null)                         { sql.append("AND status=? ");  params.add(status); }
        sql.append("ORDER BY submitted_at DESC");
        return run(sql.toString(), params);
    }

    public List<Complaint> getComplaintsByCitizen(int citizenId) throws SQLException {
        return run(VIEW_SELECT + "WHERE citizen_id=? ORDER BY submitted_at DESC",
                   Collections.<Object>singletonList(citizenId));
    }

    public Complaint getByTrackingId(String tid) throws SQLException {
        List<Complaint> l = run(VIEW_SELECT + "WHERE tracking_id=?", Collections.<Object>singletonList(tid));
        return l.isEmpty() ? null : l.get(0);
    }

    /** Full audit trail of one complaint (oldest first). */
    public List<StatusHistory> getHistory(int complaintId) throws SQLException {
        String sql = "SELECT h.old_status, h.new_status, h.remarks, h.changed_at, a.full_name " +
                     "FROM complaint_status_history h " +
                     "LEFT JOIN admins a ON a.id = h.changed_by_admin_id " +
                     "WHERE h.complaint_id=? ORDER BY h.history_id";
        List<StatusHistory> list = new ArrayList<>();
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setInt(1, complaintId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("changed_at");
                    list.add(new StatusHistory(rs.getString("old_status"), rs.getString("new_status"),
                            rs.getString("full_name"), rs.getString("remarks"),
                            ts != null ? ts.toLocalDateTime() : null));
                }
            }
        }
        return list;
    }

    // ══ ADMIN: update status  (ACID transaction) ══════════════════════════════
    /**
     * Atomically (1) locks the complaint row, (2) checks the officer may touch it,
     * (3) updates status/remarks/assignee, and (4) verifies that the trigger wrote
     * the audit row. Any failure rolls the whole unit back.
     *
     *  A - all steps happen or none do          (commit / rollback)
     *  C - ENUM + FK + CHECK constraints are enforced by the database
     *  I - SELECT ... FOR UPDATE stops two admins editing the same complaint at once
     *  D - committed history rows are permanent (and append-only via triggers)
     */
    public boolean updateStatus(Admin admin, int complaintId, String newStatus, String remarks)
            throws SQLException {
        if (!STATUSES.contains(newStatus))
            throw new SQLException("Invalid status: " + newStatus);

        Connection con = DatabaseManager.getConnection();
        boolean oldAuto = con.getAutoCommit();
        con.setAutoCommit(false);
        try {
            // (1) lock the row + read current state
            String oldStatus; int deptId; int citizenId; String trackingId; String subject;
            String lock = "SELECT c.status, cat.dept_id, c.citizen_id, c.tracking_id, c.subject " +
                          "FROM complaints c " +
                          "JOIN categories cat ON cat.category_id = c.category_id " +
                          "WHERE c.id=? FOR UPDATE OF c";
            try (PreparedStatement ps = con.prepareStatement(lock)) {
                ps.setInt(1, complaintId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new SQLException("Complaint not found.");
                    oldStatus  = rs.getString(1);
                    deptId     = rs.getInt(2);
                    citizenId  = rs.getInt(3);
                    trackingId = rs.getString(4);
                    subject    = rs.getString(5);
                }
            }
            // (2) authorisation
            if (!admin.isSuperAdmin() && (admin.getDeptId() == null || admin.getDeptId() != deptId))
                throw new SQLException("This complaint belongs to another department.");

            // tell the trigger WHO is making the change
            try (PreparedStatement ps = con.prepareStatement("SET @current_admin_id = ?")) {
                ps.setInt(1, admin.getId());
                ps.executeUpdate();
            }
            // (3) update  -> trigger trg_complaint_after_update logs the change
            String upd = "UPDATE complaints SET status=?, admin_remarks=?, assigned_admin_id=? WHERE id=?";
            try (PreparedStatement ps = con.prepareStatement(upd)) {
                ps.setString(1, newStatus);
                ps.setString(2, remarks);
                ps.setInt   (3, admin.getId());
                ps.setInt   (4, complaintId);
                ps.executeUpdate();
            }
            // (4) verify the audit row exists when the status really changed
            if (!oldStatus.equals(newStatus)) {
                String chk = "SELECT new_status, changed_by_admin_id FROM complaint_status_history " +
                             "WHERE complaint_id=? ORDER BY history_id DESC LIMIT 1";
                try (PreparedStatement ps = con.prepareStatement(chk)) {
                    ps.setInt(1, complaintId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next() || !newStatus.equals(rs.getString(1))
                                || rs.getInt(2) != admin.getId())
                            throw new SQLException("Audit log entry missing - change rolled back.");
                    }
                }
            }
            // (5) one notification per real status change (Resolved/Rejected are distinct types)
            if (!oldStatus.equals(newStatus)) {
                String type, title;
                if ("Resolved".equals(newStatus)) {
                    type  = Notification.RESOLVED;
                    title = "Complaint resolved";
                } else if ("Rejected".equals(newStatus)) {
                    type  = Notification.REJECTED;
                    title = "Complaint rejected";
                } else {
                    type  = Notification.STATUS_CHANGED;
                    title = "Complaint status updated";
                }
                String msg = "Complaint " + trackingId + " changed from "
                           + oldStatus + " to " + newStatus
                           + (remarks != null && !remarks.isBlank() ? " \u2014 " + remarks : "");
                NotificationDAO.insert(con, citizenId, complaintId, type, title, msg);
            }
            // Read the citizen address inside the transaction (shared connection).
            String citizenEmail = null;
            try {
                citizenEmail = new CitizenDAO().getEmailById(citizenId);
            } catch (SQLException ignore) {
                // Email context is best-effort; the status change must still commit.
            }
            con.commit();
            // After commit: one asynchronous email per real status change.
            if (!oldStatus.equals(newStatus)) {
                EmailService.sendStatusUpdate(citizenEmail, trackingId, subject,
                    oldStatus, newStatus, remarks);
            }
            return true;
        } catch (SQLException ex) {
            con.rollback();
            throw ex;
        } finally {
            try (Statement st = con.createStatement()) { st.execute("SET @current_admin_id = NULL"); }
            catch (SQLException ignored) { }
            con.setAutoCommit(oldAuto);
        }
    }

    // ══ STATS ═════════════════════════════════════════════════════════════════
    public Map<String, Integer> getStatusCounts(Admin admin) throws SQLException {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (String s : STATUSES) map.put(s, 0);
        boolean scoped = admin != null && !admin.isSuperAdmin();
        String sql = "SELECT status, COUNT(*) cnt FROM vw_complaint_details " +
                     (scoped ? "WHERE dept_id=? " : "") + "GROUP BY status";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            if (scoped) ps.setInt(1, admin.getDeptId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) map.put(rs.getString("status"), rs.getInt("cnt"));
            }
        }
        return map;
    }

    // ══ Helpers ═══════════════════════════════════════════════════════════════
    private List<Complaint> run(String sql, List<Object> params) throws SQLException {
        List<Complaint> list = new ArrayList<>();
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        }
        return list;
    }

    private Complaint map(ResultSet rs) throws SQLException {
        Complaint c = new Complaint();
        c.setId          (rs.getInt   ("id"));
        c.setTrackingId  (rs.getString("tracking_id"));
        c.setCitizenId   (rs.getInt   ("citizen_id"));
        c.setCitizenName (rs.getString("citizen_name"));
        c.setCategoryId  (rs.getInt   ("category_id"));
        c.setCategory    (rs.getString("category_name"));
        c.setDepartmentName(rs.getString("department_name"));
        c.setSubject     (rs.getString("subject"));
        c.setDescription (rs.getString("description"));
        c.setStatus      (rs.getString("status"));
        int adm = rs.getInt("assigned_admin_id");
        c.setAssignedAdminId(rs.wasNull() ? null : adm);
        c.setAssignedAdminName(rs.getString("assigned_admin_name"));
        c.setAdminRemarks(rs.getString("admin_remarks"));
        Timestamp sub = rs.getTimestamp("submitted_at");
        if (sub != null) c.setSubmittedAt(sub.toLocalDateTime());
        Timestamp upd = rs.getTimestamp("updated_at");
        if (upd != null) c.setUpdatedAt(upd.toLocalDateTime());
        Timestamp res = rs.getTimestamp("resolved_at");
        if (res != null) c.setResolvedAt(res.toLocalDateTime());
        return c;
    }
}
