package citizen.dao;

import citizen.model.Admin;
import citizen.model.ComplaintAttachment;
import citizen.util.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Metadata access for complaint_attachments.
 *
 * Files live on disk under uploads/; only metadata and relative paths are
 * stored in MySQL. Inserts use the caller's transaction connection so the
 * complaint, its attachments and its notification commit atomically.
 */
public class AttachmentDAO {

    /**
     * Inserts one metadata row per attachment on the caller's connection.
     * Never commits, rolls back or closes the connection.
     */
    public static void insertBatch(Connection con, int complaintId,
                                   List<ComplaintAttachment> attachments) throws SQLException {
        if (attachments == null || attachments.isEmpty()) return;
        String sql = "INSERT INTO complaint_attachments " +
                     "(complaint_id, file_name, file_path, file_type, file_size) " +
                     "VALUES (?,?,?,?,?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (ComplaintAttachment a : attachments) {
                ps.setInt   (1, complaintId);
                ps.setString(2, a.getFileName());
                ps.setString(3, a.getFilePath());
                ps.setString(4, a.getFileType());
                ps.setLong  (5, a.getFileSize());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Attachments for one complaint, newest metadata order (insertion order).
     * SUPER_ADMIN may read any complaint; a DEPT_OFFICER only their own
     * department. The department is checked before the attachment query runs.
     */
    public List<ComplaintAttachment> getForComplaint(Admin admin, int complaintId) throws SQLException {
        validateAdmin(admin);
        Integer deptId = getComplaintDepartment(complaintId);
        if (deptId == null) {
            throw new SQLException("Complaint not found.");
        }
        if (!admin.isSuperAdmin()) {
            Integer ownDeptId = admin.getDeptId();
            if (ownDeptId == null) {
                throw new SQLException("Department officer has no assigned department.");
            }
            if (!ownDeptId.equals(deptId)) {
                throw new SQLException("Access denied: this complaint belongs to another department.");
            }
        }

        String sql = "SELECT attachment_id, complaint_id, file_name, file_path, " +
                     "file_type, file_size, uploaded_at " +
                     "FROM complaint_attachments WHERE complaint_id=? " +
                     "ORDER BY attachment_id";
        List<ComplaintAttachment> list = new ArrayList<>();
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setInt(1, complaintId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ComplaintAttachment a = new ComplaintAttachment();
                    a.setAttachmentId(rs.getInt("attachment_id"));
                    a.setComplaintId (rs.getInt("complaint_id"));
                    a.setFileName    (rs.getString("file_name"));
                    a.setFilePath    (rs.getString("file_path"));
                    a.setFileType    (rs.getString("file_type"));
                    a.setFileSize    (rs.getLong("file_size"));
                    Timestamp ts = rs.getTimestamp("uploaded_at");
                    if (ts != null) a.setUploadedAt(ts.toLocalDateTime());
                    list.add(a);
                }
            }
        }
        return list;
    }

    /** Department of one complaint, or null when the complaint does not exist. */
    private Integer getComplaintDepartment(int complaintId) throws SQLException {
        String sql = "SELECT cat.dept_id FROM complaints c " +
                     "JOIN categories cat ON cat.category_id = c.category_id " +
                     "WHERE c.id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setInt(1, complaintId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                int dept = rs.getInt(1);
                return rs.wasNull() ? null : dept;
            }
        }
    }

    private void validateAdmin(Admin admin) throws SQLException {
        if (admin == null) {
            throw new SQLException("Not authenticated.");
        }
        if (!Admin.ROLE_SUPER.equals(admin.getRole()) && !Admin.ROLE_DEPT.equals(admin.getRole())) {
            throw new SQLException("Unsupported admin role.");
        }
    }
}
