package citizen.dao;

import citizen.model.Admin;
import citizen.model.ComplaintReportRow;
import citizen.model.Department;
import citizen.util.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ReportDAO {

    private static final String REPORT_SQL =
        "SELECT v.tracking_id, v.citizen_name, v.cnic, " +
        "ci.email, ci.phone, ci.address, " +
        "ct.name AS city_name, p.name AS province_name, " +
        "v.department_name, v.category_name, v.subject, v.description, " +
        "v.status, v.assigned_admin_name, v.admin_remarks, " +
        "v.submitted_at, v.updated_at, v.resolved_at " +
        "FROM vw_complaint_details v " +
        "JOIN citizens ci ON ci.id = v.citizen_id " +
        "LEFT JOIN cities ct ON ct.city_id = ci.city_id " +
        "LEFT JOIN provinces p ON p.province_id = ct.province_id " +
        "WHERE v.dept_id = ? " +
        "ORDER BY v.submitted_at DESC, v.tracking_id DESC";

    public List<Department> getAvailableDepartments(Admin admin) throws SQLException {
        validateAdmin(admin);
        List<Department> list = new ArrayList<>();
        if (admin.isSuperAdmin()) {
            String sql = "SELECT dept_id, name FROM departments ORDER BY name";
            try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Department(rs.getInt("dept_id"), rs.getString("name")));
                }
            }
            return list;
        }

        Integer deptId = admin.getDeptId();
        if (deptId == null) {
            throw new SQLException("Department officer has no assigned department.");
        }
        String sql = "SELECT dept_id, name FROM departments WHERE dept_id = ?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setInt(1, deptId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Department(rs.getInt("dept_id"), rs.getString("name")));
                }
            }
        }
        return list;
    }

    public List<ComplaintReportRow> getDepartmentReport(Admin admin, int departmentId) throws SQLException {
        int effectiveDeptId = resolveDepartmentId(admin, departmentId);
        List<ComplaintReportRow> list = new ArrayList<>();
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(REPORT_SQL)) {
            ps.setInt(1, effectiveDeptId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    private int resolveDepartmentId(Admin admin, int departmentId) throws SQLException {
        validateAdmin(admin);
        int effective;
        if (admin.isSuperAdmin()) {
            if (departmentId <= 0) {
                throw new SQLException("A department must be selected.");
            }
            effective = departmentId;
        } else {
            Integer ownDeptId = admin.getDeptId();
            if (ownDeptId == null) {
                throw new SQLException("Department officer has no assigned department.");
            }
            if (departmentId != ownDeptId.intValue()) {
                throw new SQLException("Access denied: report belongs to another department.");
            }
            effective = ownDeptId;
        }
        if (!departmentExists(effective)) {
            throw new SQLException("Department not found.");
        }
        return effective;
    }

    private void validateAdmin(Admin admin) throws SQLException {
        if (admin == null) {
            throw new SQLException("Not authenticated.");
        }
        if (!Admin.ROLE_SUPER.equals(admin.getRole()) && !Admin.ROLE_DEPT.equals(admin.getRole())) {
            throw new SQLException("Unsupported admin role.");
        }
    }

    private boolean departmentExists(int departmentId) throws SQLException {
        String sql = "SELECT 1 FROM departments WHERE dept_id = ?";
        Connection con = DatabaseManager.getConnection();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, departmentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private ComplaintReportRow mapRow(ResultSet rs) throws SQLException {
        ComplaintReportRow row = new ComplaintReportRow();
        row.setTrackingId(rs.getString("tracking_id"));
        row.setCitizenName(rs.getString("citizen_name"));
        row.setCnic(rs.getString("cnic"));
        row.setEmail(rs.getString("email"));
        row.setPhone(rs.getString("phone"));
        row.setAddress(rs.getString("address"));
        row.setCityName(rs.getString("city_name"));
        row.setProvinceName(rs.getString("province_name"));
        row.setDepartmentName(rs.getString("department_name"));
        row.setCategoryName(rs.getString("category_name"));
        row.setSubject(rs.getString("subject"));
        row.setDescription(rs.getString("description"));
        row.setStatus(rs.getString("status"));
        row.setAssignedAdminName(rs.getString("assigned_admin_name"));
        row.setAdminRemarks(rs.getString("admin_remarks"));
        row.setSubmittedAt(toLocalDateTime(rs.getTimestamp("submitted_at")));
        row.setUpdatedAt(toLocalDateTime(rs.getTimestamp("updated_at")));
        row.setResolvedAt(toLocalDateTime(rs.getTimestamp("resolved_at")));
        return row;
    }

    private LocalDateTime toLocalDateTime(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
