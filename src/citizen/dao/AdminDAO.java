package citizen.dao;

import citizen.model.Admin;
import citizen.util.DatabaseManager;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class AdminDAO {

    /**
     * Salted login: load the row by username, then verify
     * SHA-256(salt + password) in Java (constant-time compare).
     * Returns null when the credentials are wrong or the account is disabled.
     */
    public Admin login(String username, String plainPassword) throws SQLException {
        String sql = "SELECT a.*, d.name AS dept_name FROM admins a " +
                     "LEFT JOIN departments d ON d.dept_id = a.dept_id " +
                     "WHERE a.username = ? AND a.is_active = 1";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                if (!DatabaseManager.verifyPassword(plainPassword,
                        rs.getString("salt"), rs.getString("password_hash"))) return null;
                Admin a = new Admin();
                a.setId      (rs.getInt   ("id"));
                a.setUsername(rs.getString("username"));
                a.setFullName(rs.getString("full_name"));
                a.setEmail   (rs.getString("email"));
                a.setRole    (rs.getString("role"));
                int dept = rs.getInt("dept_id");
                a.setDeptId  (rs.wasNull() ? null : dept);
                a.setDeptName(rs.getString("dept_name"));
                a.setActive  (true);
                return a;
            }
        }
    }

    /**
     * Recipients for a new-complaint alert: every active SUPER_ADMIN plus the
     * active DEPT_OFFICERs that own {@code deptId}. Uses the caller's
     * connection so it participates in the surrounding transaction.
     */
    public List<String> getAlertRecipients(Connection con, int deptId) throws SQLException {
        String sql = "SELECT email FROM admins " +
                     "WHERE is_active=1 AND email IS NOT NULL AND email<>'' " +
                     "AND (role='SUPER_ADMIN' OR (role='DEPT_OFFICER' AND dept_id=?)) " +
                     "ORDER BY email";
        List<String> list = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, deptId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String email = rs.getString(1);
                    if (email != null && !email.trim().isEmpty()) list.add(email.trim());
                }
            }
        }
        return list;
    }
}
