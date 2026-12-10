package citizen.ui;

import citizen.dao.CitizenDAO;
import citizen.model.Admin;
import citizen.util.AppTheme;
import citizen.util.DatabaseManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Main frame for Admin.
 * Tabs: Citizens | Complaints | Statistics | Reports | About
 */
public class AdminMainFrame extends JFrame {

    private final Admin      admin;
    private final CitizenDAO dao = new CitizenDAO();

    private StatisticsPanel   statsPanel;
    private CitizenListPanel  listPanel;
    private AdminComplaintsPanel complaintsPanel;
    private AdminReportsPanel reportsPanel;

    public AdminMainFrame(Admin admin) {
        super("🏛  IDENTIX – Admin Panel  [" + admin.getFullName() + " | " + admin.getRoleLabel() + "]");
        this.admin = admin;
        AppTheme.applyGlobalDefaults();
        buildUI();
        setupWindow();
    }

    private void setupWindow() {
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                int r = JOptionPane.showConfirmDialog(AdminMainFrame.this,
                    "Logout and exit?", "Confirm Exit", JOptionPane.YES_NO_OPTION);
                if (r == JOptionPane.YES_OPTION) {
                    DatabaseManager.closeConnection();
                    System.exit(0);
                }
            }
        });
        setSize(1200, 740);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);
        setVisible(true);
    }

    private void buildUI() {
        getContentPane().setBackground(AppTheme.BG_MAIN);
        add(buildHeader(), BorderLayout.NORTH);

        statsPanel      = new StatisticsPanel(dao);
        listPanel       = new CitizenListPanel(dao, () -> statsPanel.refresh());
        complaintsPanel = new AdminComplaintsPanel(admin);
        reportsPanel    = new AdminReportsPanel(admin);

        JTabbedPane tabs = new JTabbedPane(JTabbedPane.TOP);
        tabs.setFont(AppTheme.FONT_SUBTITLE);
        tabs.setBackground(AppTheme.BG_MAIN);
        tabs.addTab("👥  Citizens",    listPanel);
        tabs.addTab("📋  Complaints",  complaintsPanel);
        tabs.addTab("📊  Statistics",  statsPanel);
        tabs.addTab("Reports",         reportsPanel);
        tabs.addTab("ℹ  About",        buildAboutPanel());

        add(tabs, BorderLayout.CENTER);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setBackground(AppTheme.BG_HEADER);
        header.setBorder(new EmptyBorder(12, 24, 12, 24));

        // Left
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.setBackground(AppTheme.BG_HEADER);
        // IDENTIX logo block
        JPanel logoBlock = new JPanel();
        logoBlock.setLayout(new BoxLayout(logoBlock, BoxLayout.Y_AXIS));
        logoBlock.setBackground(AppTheme.BG_HEADER);
        JLabel logoName = new JLabel("IDENTIX");
        logoName.setFont(new Font("Segoe UI", Font.BOLD, 26));
        logoName.setForeground(Color.WHITE);
        JLabel logoSub1 = new JLabel("GOVERNMENT CITIZEN SERVICES");
        logoSub1.setFont(new Font("Segoe UI", Font.BOLD, 9));
        logoSub1.setForeground(new Color(255,255,255,180));
        JLabel logoSub2 = new JLabel("IDENTITY & CIVIC SOLUTIONS");
        logoSub2.setFont(new Font("Segoe UI", Font.PLAIN, 9));
        logoSub2.setForeground(new Color(255,255,255,140));
        JLabel loggedAs = new JLabel("Admin: " + admin.getFullName() + "  |  " + admin.getRoleLabel().toUpperCase());
        loggedAs.setFont(new Font("Segoe UI", Font.BOLD, 10));
        loggedAs.setForeground(new Color(0x0E9F6E));
        logoBlock.add(logoName);
        logoBlock.add(logoSub1);
        logoBlock.add(logoSub2);
        logoBlock.add(Box.createVerticalStrut(4));
        logoBlock.add(loggedAs);
        left.add(logoBlock);
        header.add(left, BorderLayout.WEST);

        // Right: clock + logout
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 0));
        right.setBackground(AppTheme.BG_HEADER);
        JLabel clock = new JLabel();
        clock.setFont(AppTheme.FONT_BODY);
        clock.setForeground(new Color(255,255,255,200));
        new javax.swing.Timer(1000, e -> clock.setText(
            java.time.LocalDateTime.now().format(
                java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm:ss"))
        )).start();

        JButton btnLogout = AppTheme.dangerButton("⏻  Logout");
        btnLogout.addActionListener(e -> {
            dispose();
            new LoginFrame();
        });

        right.add(clock); right.add(btnLogout);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JPanel buildAboutPanel() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(AppTheme.BG_CARD);
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(AppTheme.BG_CARD);
        card.setBorder(new EmptyBorder(32, 48, 32, 48));

        JLabel title = new JLabel("IDENTIX – Government Citizen Services");
        title.setFont(AppTheme.FONT_TITLE);
        title.setForeground(AppTheme.PRIMARY);
        title.setAlignmentX(CENTER_ALIGNMENT);
        card.add(title);
        card.add(Box.createVerticalStrut(20));

        String[][] info = {
            {"Version",  "2.0"},
            {"Platform", "Java Swing + Apache Ant + MySQL"},
            {"IDE",      "Apache NetBeans"},
            {"Database", "MySQL Workbench"},
            {"Features", "Login, Register, Admin & Citizen Dashboards, Complaints"},
        };
        for (String[] row : info) {
            JPanel rp = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
            rp.setBackground(AppTheme.BG_CARD);
            JLabel k = new JLabel(row[0] + ":  ");
            k.setFont(AppTheme.FONT_SUBTITLE); k.setForeground(AppTheme.PRIMARY);
            k.setPreferredSize(new Dimension(120, 22));
            JLabel v = new JLabel(row[1]);
            v.setFont(AppTheme.FONT_BODY); v.setForeground(AppTheme.TEXT_SECONDARY);
            rp.add(k); rp.add(v); rp.setAlignmentX(LEFT_ALIGNMENT);
            card.add(rp);
        }
        p.add(card);
        return p;
    }
}
