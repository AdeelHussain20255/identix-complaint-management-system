package citizen.ui;

import citizen.dao.AdminDAO;
import citizen.dao.CitizenDAO;
import citizen.model.Admin;
import citizen.model.Citizen;
import citizen.util.AppTheme;
import citizen.util.DatabaseManager;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;

/**
 * First screen shown to the user.
 * Two tabs: Admin Login | Citizen Login
 * Links to CitizenRegisterFrame for new users.
 */
public class LoginFrame extends JFrame {

    private final AdminDAO   adminDAO   = new AdminDAO();
    private final CitizenDAO citizenDAO = new CitizenDAO();

    // Admin fields
    private JTextField     tfAdminUser;
    private JPasswordField pfAdminPass;

    // Citizen fields
    private JTextField     tfCitizenEmail;
    private JPasswordField pfCitizenPass;

    public LoginFrame() {
        super("IDENTIX – Government Citizen Services");
        AppTheme.applyGlobalDefaults();
        buildUI();
        setSize(480, 560);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);
        setVisible(true);
    }

    // ── UI ────────────────────────────────────────────────────────────────────
    private void buildUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(AppTheme.BG_MAIN);

        // Header
        root.add(buildHeader(), BorderLayout.NORTH);

        // Tabbed login
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(AppTheme.FONT_SUBTITLE);
        tabs.addTab("🔐  Admin Login",   buildAdminTab());
        tabs.addTab("👤  Citizen Login",  buildCitizenTab());
        tabs.setBackground(AppTheme.BG_CARD);

        JPanel center = new JPanel(new GridBagLayout());
        center.setBackground(AppTheme.BG_MAIN);
        center.setBorder(new EmptyBorder(20, 40, 20, 40));
        center.add(tabs);

        root.add(center, BorderLayout.CENTER);
        root.add(buildFooter(), BorderLayout.SOUTH);
        setContentPane(root);
    }

    private JPanel buildHeader() {
        JPanel p = new JPanel(new GridLayout(2, 1, 0, 4));
        p.setBackground(AppTheme.BG_HEADER);
        p.setBorder(new EmptyBorder(24, 0, 20, 0));

        JLabel icon = new JLabel("🏛", SwingConstants.CENTER);
        icon.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 44));

        JLabel title = new JLabel("IDENTIX", SwingConstants.CENTER);
        title.setFont(AppTheme.FONT_TITLE);
        title.setForeground(Color.WHITE);

        p.add(icon);
        p.add(title);
        return p;
    }

    // ── Admin tab ─────────────────────────────────────────────────────────────
    private JPanel buildAdminTab() {
        JPanel p = formPanel();

        tfAdminUser = field("Username");
        pfAdminPass = passField("Password");

        addRow(p, "Username",  tfAdminUser, 0);
        addRow(p, "Password",  pfAdminPass, 1);

        JButton btnLogin = AppTheme.primaryButton("Login as Admin");
        btnLogin.setPreferredSize(new Dimension(300, 40));
        btnLogin.addActionListener(e -> doAdminLogin());

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 2; gc.gridwidth = 2;
        gc.insets = new Insets(20, 8, 8, 8);
        p.add(btnLogin, gc);

        // Enter key
        KeyAdapter enter = new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) doAdminLogin();
            }
        };
        tfAdminUser.addKeyListener(enter);
        pfAdminPass.addKeyListener(enter);

        return p;
    }

    // ── Citizen tab ───────────────────────────────────────────────────────────
    private JPanel buildCitizenTab() {
        JPanel p = formPanel();

        tfCitizenEmail = field("Email address");
        pfCitizenPass  = passField("Password");

        addRow(p, "Email",    tfCitizenEmail, 0);
        addRow(p, "Password", pfCitizenPass,  1);

        JButton btnLogin = AppTheme.accentButton("Login as Citizen");
        btnLogin.setPreferredSize(new Dimension(300, 40));
        btnLogin.addActionListener(e -> doCitizenLogin());

        JButton btnReg = new JButton("New citizen? Register here");
        btnReg.setBorderPainted(false);
        btnReg.setContentAreaFilled(false);
        btnReg.setForeground(AppTheme.PRIMARY_LIGHT);
        btnReg.setFont(AppTheme.FONT_SMALL);
        btnReg.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnReg.addActionListener(e -> {
            new CitizenRegisterFrame();
            dispose();
        });

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 2; gc.gridwidth = 2;
        gc.insets = new Insets(20, 8, 4, 8);
        p.add(btnLogin, gc);

        gc.gridy = 3; gc.insets = new Insets(4, 8, 8, 8);
        p.add(btnReg, gc);

        KeyAdapter enter = new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) doCitizenLogin();
            }
        };
        tfCitizenEmail.addKeyListener(enter);
        pfCitizenPass.addKeyListener(enter);

        return p;
    }

    // ── Login actions ─────────────────────────────────────────────────────────
    private void doAdminLogin() {
        String user = tfAdminUser.getText().trim();
        String pass = new String(pfAdminPass.getPassword());
        if (user.isEmpty() || pass.isEmpty()) {
            warn("Please enter username and password."); return;
        }
        try {
            Admin admin = adminDAO.login(user, pass);
            if (admin != null) {
                dispose();
                new AdminMainFrame(admin);
            } else {
                warn("Invalid admin credentials.");
                pfAdminPass.setText("");
            }
        } catch (Exception ex) {
            error(ex.getMessage());
        }
    }

    private void doCitizenLogin() {
        String email = tfCitizenEmail.getText().trim();
        String pass  = new String(pfCitizenPass.getPassword());
        if (email.isEmpty() || pass.isEmpty()) {
            warn("Please enter email and password."); return;
        }
        try {
            Citizen c = citizenDAO.login(email, pass);
            if (c != null) {
                dispose();
                new CitizenDashboardFrame(c);
            } else {
                warn("Invalid email or password (or account deactivated).");
                pfCitizenPass.setText("");
            }
        } catch (Exception ex) {
            error(ex.getMessage());
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private JPanel formPanel() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(AppTheme.BG_CARD);
        p.setBorder(new EmptyBorder(24, 24, 24, 24));
        return p;
    }

    private void addRow(JPanel p, String label, JComponent field, int row) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 8, 6, 8);
        gc.anchor = GridBagConstraints.WEST;

        gc.gridx = 0; gc.gridy = row;
        JLabel lbl = new JLabel(label + ":");
        lbl.setFont(AppTheme.FONT_BODY);
        p.add(lbl, gc);

        gc.gridx = 1; gc.fill = GridBagConstraints.HORIZONTAL;
        field.setPreferredSize(new Dimension(200, 32));
        p.add(field, gc);
    }

    private JTextField  field(String hint)    { return new JTextField(hint.length() + 5); }
    private JPasswordField passField(String h){ return new JPasswordField(h.length() + 5); }

    private JPanel buildFooter() {
        JPanel p = new JPanel();
        p.setBackground(AppTheme.BG_MAIN);
        JLabel lbl = new JLabel("© 2024 National Civil Registration Portal");
        lbl.setFont(AppTheme.FONT_SMALL);
        lbl.setForeground(AppTheme.TEXT_SECONDARY);
        p.add(lbl);
        return p;
    }

    private void warn (String msg) { JOptionPane.showMessageDialog(this, msg, "Warning",  JOptionPane.WARNING_MESSAGE); }
    private void error(String msg) { JOptionPane.showMessageDialog(this, msg, "Error",    JOptionPane.ERROR_MESSAGE); }
}
