package citizen.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * MySQL connection manager + salted password hashing.
 *
 * Credentials are NOT stored in source code any more. They are read from
 * db.properties (see db.properties.example). Lookup order:
 *   1. file given with  -Didentix.config=/path/to/db.properties
 *   2. ./db.properties   (project folder - NetBeans working directory)
 *   3. db.properties on the classpath
 *   4. environment variables IDENTIX_DB_HOST / _PORT / _NAME / _USER / _PASSWORD
 */
public class DatabaseManager {

    private static final Properties CONFIG = loadConfig();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static Connection connection = null;

    // ── Configuration ────────────────────────────────────────────────────────
    private static Properties loadConfig() {
        Properties p = new Properties();
        String custom = System.getProperty("identix.config");
        File[] candidates = {
            custom != null ? new File(custom) : null,
            new File("db.properties")
        };
        for (File f : candidates) {
            if (f != null && f.isFile()) {
                try (InputStream in = new FileInputStream(f)) {
                    p.load(in);
                    return p;
                } catch (IOException ignored) { }
            }
        }
        try (InputStream in = DatabaseManager.class.getResourceAsStream("/db.properties")) {
            if (in != null) { p.load(in); return p; }
        } catch (IOException ignored) { }
        return p;   // empty -> environment variables / defaults are used
    }

    private static String cfg(String key, String envName, String def) {
        String v = CONFIG.getProperty(key);
        if (v == null || v.isBlank()) v = System.getenv(envName);
        return (v == null || v.isBlank()) ? def : v.trim();
    }

    private static String buildUrl() {
        return "jdbc:mysql://" + cfg("db.host", "IDENTIX_DB_HOST", "localhost")
             + ":" + cfg("db.port", "IDENTIX_DB_PORT", "3306")
             + "/" + cfg("db.name", "IDENTIX_DB_NAME", "citizen_management")
             + "?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
    }

    // ── Connection ───────────────────────────────────────────────────────────
    /** Returns (or re-opens) the shared connection. */
    public static synchronized Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed() || !connection.isValid(2)) {
            try {
                Class.forName("com.mysql.cj.jdbc.Driver");
            } catch (ClassNotFoundException e) {
                throw new SQLException(
                    "MySQL JDBC driver not found.\n" +
                    "Add mysql-connector-j-x.x.x.jar to the lib/ folder\n" +
                    "and add it to Project Libraries in NetBeans.", e);
            }
            String password = cfg("db.password", "IDENTIX_DB_PASSWORD", "");
            if (password.isEmpty() && CONFIG.isEmpty()) {
                throw new SQLException(
                    "db.properties not found.\n" +
                    "Copy db.properties.example to db.properties and enter your MySQL credentials.");
            }
            connection = DriverManager.getConnection(buildUrl(),
                    cfg("db.user", "IDENTIX_DB_USER", "root"), password);
        }
        return connection;
    }

    /** Call once at application startup to verify connectivity. */
    public static void initializeDatabase() throws SQLException {
        getConnection();
    }

    public static synchronized void closeConnection() {
        try {
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // ── Salted SHA-256 password hashing ──────────────────────────────────────
    /** Generates a fresh random 128-bit salt as 32 hex characters. */
    public static String generateSalt() {
        byte[] b = new byte[16];
        RANDOM.nextBytes(b);
        return toHex(b);
    }

    /** hash = SHA-256( salt + password ), returned as 64 hex characters. */
    public static String hashPassword(String plain, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return toHex(md.digest((salt + plain).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    /** Constant-time comparison of a password attempt against the stored hash. */
    public static boolean verifyPassword(String plain, String salt, String storedHash) {
        if (plain == null || salt == null || storedHash == null) return false;
        byte[] a = hashPassword(plain, salt).getBytes(StandardCharsets.UTF_8);
        byte[] b = storedHash.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte x : bytes) sb.append(String.format("%02x", x));
        return sb.toString();
    }
}
