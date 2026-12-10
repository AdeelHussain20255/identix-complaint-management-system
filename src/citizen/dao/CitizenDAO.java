package citizen.dao;

import citizen.model.Citizen;
import citizen.model.Notification;
import citizen.util.DatabaseManager;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.*;

public class CitizenDAO {

    /** citizens + city + province in one flat row (city/province are normalised tables). */
    private static final String BASE_SELECT =
        "SELECT ci.*, ct.name AS city, p.name AS province " +
        "FROM citizens ci " +
        "LEFT JOIN cities    ct ON ct.city_id = ci.city_id " +
        "LEFT JOIN provinces p  ON p.province_id = ct.province_id ";

    // ── CREATE ────────────────────────────────────────────────────────────────
    public boolean addCitizen(Citizen c) throws SQLException {
        Connection con = DatabaseManager.getConnection();
        boolean oldAuto = con.getAutoCommit();
        con.setAutoCommit(false);                       // city lookup + insert = one unit
        try {
            Integer cityId = resolveCityId(con, c.getCity(), c.getProvince());
            String sql = "INSERT INTO citizens (cnic,first_name,last_name,gender,date_of_birth," +
                         "email,phone,address,city_id,password_hash,salt,is_active) " +
                         "VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
            boolean ok;
            try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1,  c.getCnic());
                ps.setString(2,  c.getFirstName());
                ps.setString(3,  c.getLastName());
                ps.setString(4,  c.getGender());
                ps.setDate  (5,  c.getDateOfBirth() != null ? Date.valueOf(c.getDateOfBirth()) : null);
                ps.setString(6,  c.getEmail());
                ps.setString(7,  c.getPhone());
                ps.setString(8,  c.getAddress());
                if (cityId == null) ps.setNull(9, java.sql.Types.INTEGER); else ps.setInt(9, cityId);
                ps.setString(10, c.getPasswordHash());
                ps.setString(11, c.getSalt());
                ps.setBoolean(12, c.isActive());
                ok = ps.executeUpdate() > 0;
                if (ok) {
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next())
                            throw new SQLException("No generated key returned for citizen.");
                        c.setId(keys.getInt(1));
                    }
                    NotificationDAO.insert(con, c.getId(), null, Notification.REGISTRATION,
                        "Welcome to IDENTIX",
                        "Hello " + c.getFirstName() +
                        ", your citizen account was registered successfully.");
                }
            }
            con.commit();
            return ok;
        } catch (SQLException ex) {
            con.rollback();
            throw ex;
        } finally {
            con.setAutoCommit(oldAuto);
        }
    }

    /** Finds (or creates) the city + province rows and returns city_id; null if no city given. */
    private Integer resolveCityId(Connection con, String city, String province) throws SQLException {
        if (city == null || city.trim().isEmpty()) return null;
        String prov = (province == null || province.trim().isEmpty()) ? "Federal" : province.trim();
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT IGNORE INTO provinces(name) VALUES (?)")) {
            ps.setString(1, prov); ps.executeUpdate();
        }
        int provId;
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT province_id FROM provinces WHERE name=?")) {
            ps.setString(1, prov);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); provId = rs.getInt(1); }
        }
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT IGNORE INTO cities(name,province_id) VALUES (?,?)")) {
            ps.setString(1, city.trim()); ps.setInt(2, provId); ps.executeUpdate();
        }
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT city_id FROM cities WHERE name=? AND province_id=?")) {
            ps.setString(1, city.trim()); ps.setInt(2, provId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    // ── READ ALL ──────────────────────────────────────────────────────────────
    public List<Citizen> getAllCitizens() throws SQLException {
        List<Citizen> list = new ArrayList<>();
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery(BASE_SELECT + "ORDER BY ci.id DESC")) {
            while (rs.next()) list.add(map(rs));
        }
        return list;
    }

    // ── READ BY ID ────────────────────────────────────────────────────────────
    public Citizen getCitizenById(int id) throws SQLException {
        try (PreparedStatement ps = DatabaseManager.getConnection()
                .prepareStatement(BASE_SELECT + "WHERE ci.id=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        }
        return null;
    }

    // ── READ EMAIL ────────────────────────────────────────────────────────────
    /** Lightweight lookup used by the email notification flow. */
    public String getEmailById(int id) throws SQLException {
        try (PreparedStatement ps = DatabaseManager.getConnection()
                .prepareStatement("SELECT email FROM citizens WHERE id=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    // ── LOGIN (email + salted password) ──────────────────────────────────────
    public Citizen login(String email, String plainPassword) throws SQLException {
        try (PreparedStatement ps = DatabaseManager.getConnection()
                .prepareStatement(BASE_SELECT + "WHERE ci.email=? AND ci.is_active=1")) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Citizen c = map(rs);
                    if (DatabaseManager.verifyPassword(plainPassword, c.getSalt(), c.getPasswordHash()))
                        return c;
                }
            }
        }
        return null;
    }

    // ── SEARCH ────────────────────────────────────────────────────────────────
    public List<Citizen> searchCitizens(String kw) throws SQLException {
        String like = "%" + kw + "%";
        String sql  = BASE_SELECT + "WHERE ci.cnic LIKE ? OR ci.first_name LIKE ? " +
                      "OR ci.last_name LIKE ? OR ct.name LIKE ? OR ci.phone LIKE ? OR ci.email LIKE ? " +
                      "ORDER BY ci.id DESC";
        List<Citizen> list = new ArrayList<>();
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            for (int i = 1; i <= 6; i++) ps.setString(i, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        }
        return list;
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────
    public boolean updateCitizen(Citizen c) throws SQLException {
        Connection con = DatabaseManager.getConnection();
        boolean oldAuto = con.getAutoCommit();
        con.setAutoCommit(false);
        try {
            Integer cityId = resolveCityId(con, c.getCity(), c.getProvince());
            String sql = "UPDATE citizens SET first_name=?,last_name=?,gender=?,date_of_birth=?," +
                         "email=?,phone=?,address=?,city_id=?,is_active=? WHERE id=?";
            boolean ok;
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, c.getFirstName());
                ps.setString(2, c.getLastName());
                ps.setString(3, c.getGender());
                ps.setDate  (4, c.getDateOfBirth() != null ? Date.valueOf(c.getDateOfBirth()) : null);
                ps.setString(5, c.getEmail());
                ps.setString(6, c.getPhone());
                ps.setString(7, c.getAddress());
                if (cityId == null) ps.setNull(8, java.sql.Types.INTEGER); else ps.setInt(8, cityId);
                ps.setBoolean(9, c.isActive());
                ps.setInt   (10, c.getId());
                ok = ps.executeUpdate() > 0;
            }
            con.commit();
            return ok;
        } catch (SQLException ex) {
            con.rollback();
            throw ex;
        } finally {
            con.setAutoCommit(oldAuto);
        }
    }

    // ── UPDATE PASSWORD (new salt every time) ────────────────────────────────
    public boolean updatePassword(int citizenId, String newSalt, String newHash) throws SQLException {
        String sql = "UPDATE citizens SET password_hash=?, salt=? WHERE id=?";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, newHash);
            ps.setString(2, newSalt);
            ps.setInt   (3, citizenId);
            return ps.executeUpdate() > 0;
        }
    }

    // ── SOFT DELETE ───────────────────────────────────────────────────────────
    /**
     * Citizens are never physically deleted: their complaints are government
     * records (FK is ON DELETE RESTRICT). The account is just deactivated.
     */
    public boolean deactivateCitizen(int id) throws SQLException {
        try (PreparedStatement ps = DatabaseManager.getConnection()
                .prepareStatement("UPDATE citizens SET is_active=0 WHERE id=?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    // ── STATISTICS (active citizens only) ────────────────────────────────────
    public int getTotalCount() throws SQLException {
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM citizens WHERE is_active=1")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    public int getCountByGender(String gender) throws SQLException {
        String sql = "SELECT COUNT(*) FROM citizens WHERE gender=? AND is_active=1";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, gender);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : 0; }
        }
    }

    public int getCountByProvince(String province) throws SQLException {
        String sql = "SELECT COUNT(*) FROM citizens ci JOIN cities ct ON ct.city_id=ci.city_id " +
                     "JOIN provinces p ON p.province_id=ct.province_id " +
                     "WHERE p.name=? AND ci.is_active=1";
        try (PreparedStatement ps = DatabaseManager.getConnection().prepareStatement(sql)) {
            ps.setString(1, province);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : 0; }
        }
    }

    public List<String[]> getCitiesWithCount() throws SQLException {
        List<String[]> list = new ArrayList<>();
        String sql = "SELECT ct.name AS city, COUNT(*) AS cnt FROM citizens ci " +
                     "JOIN cities ct ON ct.city_id = ci.city_id WHERE ci.is_active=1 " +
                     "GROUP BY ct.city_id, ct.name ORDER BY cnt DESC";
        try (Statement st = DatabaseManager.getConnection().createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) list.add(new String[]{rs.getString("city"), rs.getString("cnt")});
        }
        return list;
    }

    // ── MAPPER ────────────────────────────────────────────────────────────────
    private Citizen map(ResultSet rs) throws SQLException {
        Citizen c = new Citizen();
        c.setId           (rs.getInt("id"));
        c.setCnic         (rs.getString("cnic"));
        c.setFirstName    (rs.getString("first_name"));
        c.setLastName     (rs.getString("last_name"));
        c.setGender       (rs.getString("gender"));
        Date dob = rs.getDate("date_of_birth");
        if (dob != null) c.setDateOfBirth(dob.toLocalDate());
        c.setEmail        (rs.getString("email"));
        c.setPhone        (rs.getString("phone"));
        c.setAddress      (rs.getString("address"));
        c.setCity         (rs.getString("city"));
        c.setProvince     (rs.getString("province"));
        c.setActive       (rs.getBoolean("is_active"));
        c.setPasswordHash (rs.getString("password_hash"));
        c.setSalt         (rs.getString("salt"));
        Timestamp ts = rs.getTimestamp("registered_date");
        if (ts != null) c.setRegisteredDate(ts.toLocalDateTime().toLocalDate().toString());
        return c;
    }
}
