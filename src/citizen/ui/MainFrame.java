package citizen.ui;

import citizen.util.DatabaseManager;

import javax.swing.*;

/**
 * Application entry point.
 * Run via NetBeans: right-click project → Run
 * Make sure mysql-connector-j-x.x.x.jar is added to Project Libraries.
 */
public class MainFrame {

    public static void main(String[] args) {
        // Apply system look & feel
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            // Test DB connectivity
            try {
                DatabaseManager.initializeDatabase();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(null,
                    "Cannot connect to MySQL database.\n\n" +
                    "Steps to fix:\n" +
                    "1. Copy db.properties.example to db.properties and set your MySQL user/password.\n" +
                    "2. Run database_setup.sql in MySQL Workbench.\n" +
                    "3. Add mysql-connector-j-x.x.x.jar to Project Libraries.\n\n" +
                    "Error: " + ex.getMessage(),
                    "Database Connection Error", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }

            new LoginFrame();
        });
    }
}
