package citizen.ui;

import citizen.dao.CitizenDAO;
import citizen.model.Citizen;
import citizen.util.AppTheme;
import citizen.util.DatabaseManager;
import citizen.util.EmailService;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Self-registration form for new citizens.
 * On success redirects to CitizenDashboardFrame.
 */
public class CitizenRegisterFrame extends JFrame {

    private final CitizenDAO dao = new CitizenDAO();

    private JTextField tfFirst, tfLast, tfCnic, tfEmail, tfPhone,
                       tfAddress, tfDob;
    private JComboBox<String> cbGender;
    private JComboBox<citizen.model.City> cbCity;
    private JPasswordField pfPass, pfConfirm;

    public CitizenRegisterFrame() {
        super("IDENTIX – Citizen Registration");
        buildUI();
        setSize(600, 720);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        setVisible(true);
    }

    private void buildUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(AppTheme.BG_MAIN);

        // Header
        JPanel hdr = new JPanel();
        hdr.setBackground(AppTheme.BG_HEADER);
        hdr.setBorder(new EmptyBorder(16, 16, 16, 16));
        JPanel hdrContent = new JPanel();
        hdrContent.setLayout(new BoxLayout(hdrContent, BoxLayout.Y_AXIS));
        hdrContent.setBackground(AppTheme.BG_HEADER);
        JLabel brandLabel = new JLabel("IDENTIX");
        brandLabel.setFont(new Font("Segoe UI", Font.BOLD, 26));
        brandLabel.setForeground(Color.WHITE);
        JLabel brandSub = new JLabel("GOVERNMENT CITIZEN SERVICES  |  IDENTITY & CIVIC SOLUTIONS");
        brandSub.setFont(new Font("Segoe UI", Font.BOLD, 9));
        brandSub.setForeground(new Color(255,255,255,170));
        JLabel regTitle = new JLabel("Citizen Self-Registration");
        regTitle.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        regTitle.setForeground(new Color(0x0E9F6E));
        hdrContent.add(brandLabel);
        hdrContent.add(brandSub);
        hdrContent.add(Box.createVerticalStrut(4));
        hdrContent.add(regTitle);
        hdr.add(hdrContent);
        root.add(hdr, BorderLayout.NORTH);

        // Scrollable form
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(AppTheme.BG_CARD);
        form.setBorder(new EmptyBorder(16, 32, 16, 32));

        tfFirst     = tf(); tfLast    = tf(); tfCnic   = tf();
        tfEmail     = tf(); tfPhone   = tf(); tfAddress = tf();
        tfDob     = tf();
        tfDob.setText("YYYY-MM-DD");

        cbGender    = combo("Male","Female","Other");
        cbCity      = CityCombo.create(null, null);

        pfPass      = new JPasswordField(20);
        pfConfirm   = new JPasswordField(20);

        int r = 0;
        addSection(form, "Personal Information", r++);
        r = addRow(form, "First Name *",    tfFirst,      r);
        r = addRow(form, "Last Name *",     tfLast,       r);
        r = addRow(form, "CNIC * (13 digits)", tfCnic,   r);
        r = addRow(form, "Date of Birth",   tfDob,        r);
        r = addRow(form, "Gender",          cbGender,     r);

        addSection(form, "Contact Information", r++);
        r = addRow(form, "Email *",         tfEmail,      r);
        r = addRow(form, "Phone",           tfPhone,      r);
        r = addRow(form, "Address",         tfAddress,    r);
        r = addRow(form, "City (province auto)", cbCity,  r);

        addSection(form, "Set Password", r++);
        r = addRow(form, "Password *",      pfPass,       r);
        r = addRow(form, "Confirm Pass *",  pfConfirm,    r);

        // Buttons
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        btnRow.setBackground(AppTheme.BG_CARD);
        JButton btnReg  = AppTheme.accentButton("✔  Register");
        JButton btnBack = AppTheme.primaryButton("← Back to Login");
        btnReg.setPreferredSize (new Dimension(160, 38));
        btnBack.setPreferredSize(new Dimension(160, 38));
        btnReg.addActionListener (e -> doRegister());
        btnBack.addActionListener(e -> { new LoginFrame(); dispose(); });
        btnRow.add(btnReg); btnRow.add(btnBack);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = r; gc.gridwidth = 2;
        gc.insets = new Insets(20, 0, 12, 0);
        form.add(btnRow, gc);

        JScrollPane scroll = new JScrollPane(form);
        scroll.setBorder(null);
        root.add(scroll, BorderLayout.CENTER);
        setContentPane(root);
    }

    private void doRegister() {
        // Validate required
        if (tfFirst.getText().trim().isEmpty() || tfLast.getText().trim().isEmpty()
                || tfCnic.getText().trim().isEmpty() || tfEmail.getText().trim().isEmpty()) {
            warn("Please fill in all required fields (marked *).");
            return;
        }
        String cnic = tfCnic.getText().trim().replaceAll("-","");
        if (!cnic.matches("\\d{13}")) {
            warn("CNIC must be 13 digits (with or without dashes).");
            return;
        }
        String pass    = new String(pfPass.getPassword());
        String confirm = new String(pfConfirm.getPassword());
        if (pass.length() < 6) { warn("Password must be at least 6 characters."); return; }
        if (!pass.equals(confirm)) { warn("Passwords do not match."); return; }

        Citizen c = new Citizen();
        c.setFirstName   (tfFirst.getText().trim());
        c.setLastName    (tfLast.getText().trim());
        c.setCnic        (cnic);
        c.setEmail       (tfEmail.getText().trim());
        c.setPhone       (tfPhone.getText().trim());
        c.setAddress     (tfAddress.getText().trim());
        c.setGender      ((String) cbGender.getSelectedItem());
        CityCombo.applyTo(cbCity, c);
        c.setActive      (true);
        String salt = DatabaseManager.generateSalt();          // unique salt per citizen
        c.setSalt        (salt);
        c.setPasswordHash(DatabaseManager.hashPassword(pass, salt));

        try {
            LocalDate dob = LocalDate.parse(tfDob.getText().trim());
            c.setDateOfBirth(dob);
        } catch (DateTimeParseException ignored) {}

        try {
            dao.addCitizen(c);
            // Send welcome email after successful registration (transaction already committed inside addCitizen).
            // Reuses the existing EmailService async mechanism; no-op when mail.enabled=false.
            EmailService.sendRegistrationWelcome(c.getEmail(), c.getFirstName());
            JOptionPane.showMessageDialog(this,
                "Registration successful!\nYou can now log in.",
                "Success", JOptionPane.INFORMATION_MESSAGE);
            new LoginFrame();
            dispose();
        } catch (Exception ex) {
            error("Registration failed: " + ex.getMessage());
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private JTextField tf() { return new JTextField(20); }

    private JComboBox<String> combo(String... items) {
        JComboBox<String> cb = new JComboBox<>(items);
        cb.setFont(AppTheme.FONT_BODY);
        return cb;
    }

    private void addSection(JPanel p, String title, int row) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = row; gc.gridwidth = 2;
        gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(16, 0, 4, 0);
        JLabel lbl = new JLabel(title);
        lbl.setFont(AppTheme.FONT_SUBTITLE);
        lbl.setForeground(AppTheme.PRIMARY);
        lbl.setBorder(BorderFactory.createMatteBorder(0,0,1,0, AppTheme.BORDER));
        lbl.setPreferredSize(new Dimension(480, 24));
        p.add(lbl, gc);
    }

    private int addRow(JPanel p, String label, JComponent field, int row) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(4, 4, 4, 4);
        gc.anchor = GridBagConstraints.WEST;

        gc.gridx = 0; gc.gridy = row;
        JLabel lbl = new JLabel(label + ":");
        lbl.setFont(AppTheme.FONT_BODY);
        lbl.setPreferredSize(new Dimension(160, 26));
        p.add(lbl, gc);

        gc.gridx = 1; gc.fill = GridBagConstraints.HORIZONTAL;
        field.setPreferredSize(new Dimension(280, 30));
        field.setFont(AppTheme.FONT_BODY);
        p.add(field, gc);
        return row + 1;
    }

    private void warn (String msg) { JOptionPane.showMessageDialog(this, msg, "Validation", JOptionPane.WARNING_MESSAGE); }
    private void error(String msg) { JOptionPane.showMessageDialog(this, msg, "Error",      JOptionPane.ERROR_MESSAGE); }
}
