package citizen.dao;

import citizen.model.Notification;
import citizen.util.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * Read/mark access to a citizen's permanent notification inbox.
 *
 * All citizen-facing operations are scoped by citizen_id, so a citizen can
 * only read or mark their own notifications. Notification rows are never
 * deleted.
 */
public class NotificationDAO {

    /**
     * Inserts one notification inside an existing transaction.
     * The supplied connection is never committed, rolled back or closed here;
     * the caller owns the transaction (CitizenDAO.addCitizen / ComplaintDAO).
     */
    public static void insert(Connection con, int citizenId, Integer complaintId,
                              String type, String title, String message) throws SQLException {
        String sql = "INSERT INTO notifications " +
                     "(citizen_id, complaint_id, notification_type, title, message) " +
                     "VALUES (?,?,?,?,?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, citizenId);
            if (complaintId == null) ps.setNull(2, Types.INTEGER);
            else                     ps.setInt(2, complaintId);
            ps.setString(3, type);
            ps.setString(4, title);
            ps.setString(5, message);
            ps.executeUpdate();
        }
    }

    /** Newest first; only the given citizen's rows. */
    public List<Notification> getByCitizen(int citizenId) throws SQLException {
        String sql = "SELECT notification_id, citizen_id, complaint_id, notification_type, " +
                     "title, message, is_read, created_at " +
                     "FROM notifications WHERE citizen_id=? " +
                     "ORDER BY created_at DESC, notification_id DESC";
        List<Notification> list = new ArrayList<>();
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setInt(1, citizenId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        }
        return list;
    }

    public int getUnreadCount(int citizenId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM notifications WHERE citizen_id=? AND is_read=0";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setInt(1, citizenId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Scoped by citizen_id so a forged id cannot touch another citizen's row. */
    public boolean markRead(int notificationId, int citizenId) throws SQLException {
        String sql = "UPDATE notifications SET is_read=1 " +
                     "WHERE notification_id=? AND citizen_id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setInt(1, notificationId);
            ps.setInt(2, citizenId);
            return ps.executeUpdate() > 0;
        }
    }

    public int markAllRead(int citizenId) throws SQLException {
        String sql = "UPDATE notifications SET is_read=1 WHERE citizen_id=? AND is_read=0";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setInt(1, citizenId);
            return ps.executeUpdate();
        }
    }

    private Notification map(ResultSet rs) throws SQLException {
        Notification n = new Notification();
        n.setNotificationId(rs.getInt("notification_id"));
        n.setCitizenId(rs.getInt("citizen_id"));
        int cid = rs.getInt("complaint_id");
        n.setComplaintId(rs.wasNull() ? null : cid);
        n.setType(rs.getString("notification_type"));
        n.setTitle(rs.getString("title"));
        n.setMessage(rs.getString("message"));
        n.setRead(rs.getBoolean("is_read"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) n.setCreatedAt(ts.toLocalDateTime());
        return n;
    }
}
