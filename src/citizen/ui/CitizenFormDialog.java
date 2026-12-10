package citizen.ui;

import citizen.model.Citizen;
import citizen.util.AppTheme;

import javax.swing.*;
import citizen.util.DatabaseManager;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Modal dialog for adding or editing a Citizen record.
 */
public class CitizenFormDialog extends JDialog {

    private Citizen citizen;
    private boolean saved = false;

    // Form fields
    private JTextField tfCnic, tfFirstName, tfLastName, tfEmail, tfPhone;
    private JTextField tfAddress, tfDob;
    private JComboBox<String> cbGender;
    private JComboBox<citizen.model.City> cbCity;
    private JCheckBox chkActive;
    private JPasswordField pfPassword, pfConfirm; // only used when adding new citizen (admin)

    private static final String[] GENDERS    = {"Male", "Female", "Other"};

    public CitizenFormDialog(Frame parent, Citizen citizen) {
        super(parent, citizen == null ? "Add New Citizen" : "Edit Citizen", true);
        this.citizen = citizen;
        buildUI();
        if (citizen != null) populateFields();
        setSize(620, 680);
        setMinimumSize(new Dimension(580, 580));
        setLocationRelativeTo(parent);
    }

    private void buildUI() {
        setBackground(AppTheme.BG_MAIN);
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(AppTheme.BG_MAIN);

        // ── Header ──────────────────────────────────────────────────────────
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(AppTheme.PRIMARY);
        header.setBorder(new EmptyBorder(16, 20, 16, 20));
        JLabel title = new JLabel(citizen == null ? "➕  Add New Citizen" : "✏  Edit Citizen");
        title.setFont(AppTheme.FONT_TITLE);
        title.setForeground(AppTheme.TEXT_WHITE);
        header.add(title);
        root.add(header, BorderLayout.NORTH);

        // ── Form grid ────────────────────────────────────────────────────────
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(AppTheme.BG_CARD);
        form.setBorder(new EmptyBorder(20, 24, 10, 24));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 6, 6, 6);
        g.fill = GridBagConstraints.HORIZONTAL;

        tfCnic      = field("e.g. 3520112345671");
        tfFirstName = field("");
        tfLastName  = field("");
        tfEmail     = field("e.g. name@example.com");
        tfPhone     = field("e.g. 0300-1234567");
        tfAddress   = field("");
        tfDob       = field("YYYY-MM-DD");
        cbGender    = combo(GENDERS);
        cbCity      = CityCombo.create(citizen != null ? citizen.getCity() : null,
                                       citizen != null ? citizen.getProvince() : null);
        chkActive   = new JCheckBox("Account is active (untick to deactivate)");
        chkActive.setSelected(true);
        chkActive.setBackground(AppTheme.BG_CARD);
        chkActive.setFont(AppTheme.FONT_BODY);
        pfPassword  = new JPasswordField();
        pfPassword.setFont(AppTheme.FONT_BODY);
        pfConfirm   = new JPasswordField();
        pfConfirm.setFont(AppTheme.FONT_BODY);

        int r = 0;
        addRow(form, g, r++, "CNIC *",         tfCnic);
        addRow(form, g, r++, "First Name *",   tfFirstName);
        addRow(form, g, r++, "Last Name *",    tfLastName);
        addRow(form, g, r++, "Date of Birth *",tfDob);
        addRow(form, g, r++, "Gender *",       cbGender);
        addRow(form, g, r++, "City (province auto)", cbCity);
        addRow(form, g, r++, "Address",        tfAddress);
        addRow(form, g, r++, "Phone",          tfPhone);
        addRow(form, g, r++, "Email *",        tfEmail);
        // Password section — only shown when adding a new citizen
        if (citizen == null) {
            // Section separator label
            g.gridx=0; g.gridy=r; g.gridwidth=2;
            JLabel secLbl = new JLabel("Account Password");
            secLbl.setFont(AppTheme.FONT_SMALL);
            secLbl.setForeground(AppTheme.PRIMARY);
            form.add(secLbl, g);
            g.gridwidth=1;
            r++;
            addRow(form, g, r++, "Password *",        pfPassword);
            addRow(form, g, r++, "Confirm Password *", pfConfirm);
        }
        // Active checkbox full-width
        g.gridx=0; g.gridy=r; g.gridwidth=2;
        form.add(chkActive, g);
        g.gridwidth=1;

        JScrollPane scroll = new JScrollPane(form,
            JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setPreferredSize(new Dimension(580, 480));
        root.add(scroll, BorderLayout.CENTER);

        // ── Buttons ───────────────────────────────────────────────────────────
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 12));
        btnPanel.setBackground(AppTheme.BG_MAIN);
        btnPanel.setBorder(BorderFactory.createMatteBorder(1,0,0,0, AppTheme.BORDER));

        JButton btnCancel = AppTheme.dangerButton("  Cancel  ");
        JButton btnSave   = AppTheme.accentButton(citizen == null ? "  Add Citizen  " : "  Save Changes  ");
        btnCancel.addActionListener(e -> dispose());
        btnSave.addActionListener(e -> save());

        btnPanel.add(btnCancel);
        btnPanel.add(btnSave);
        root.add(btnPanel, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private void addRow(JPanel p, GridBagConstraints g, int row, String label, JComponent comp) {
        g.gridx=0; g.gridy=row; g.weightx=0.25;
        JLabel lbl = new JLabel(label);
        lbl.setFont(AppTheme.FONT_BODY);
        lbl.setForeground(AppTheme.TEXT_SECONDARY);
        p.add(lbl, g);
        g.gridx=1; g.weightx=0.75;
        p.add(comp, g);
    }

    private JTextField field(String placeholder) {
        JTextField tf = new JTextField();
        tf.setFont(AppTheme.FONT_BODY);
        tf.setToolTipText(placeholder);
        return tf;
    }

    private JComboBox<String> combo(String[] items) {
        JComboBox<String> cb = new JComboBox<>(items);
        cb.setFont(AppTheme.FONT_BODY);
        return cb;
    }

    private void populateFields() {
        tfCnic.setText(citizen.getCnic());
        tfFirstName.setText(citizen.getFirstName());
        tfLastName.setText(citizen.getLastName());
        tfEmail.setText(citizen.getEmail() != null ? citizen.getEmail() : "");
        tfPhone.setText(citizen.getPhone() != null ? citizen.getPhone() : "");
        tfAddress.setText(citizen.getAddress() != null ? citizen.getAddress() : "");
        tfDob.setText(citizen.getDateOfBirth() != null ? citizen.getDateOfBirth().toString() : "");
        cbGender.setSelectedItem(citizen.getGender());
        chkActive.setSelected(citizen.isActive());
    }

    private void save() {
        String cnic  = tfCnic.getText().trim();
        String first = tfFirstName.getText().trim();
        String last  = tfLastName.getText().trim();
        String dob   = tfDob.getText().trim();

        if (cnic.isEmpty() || first.isEmpty() || last.isEmpty() || dob.isEmpty()
                || tfEmail.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please fill all required fields (*).", "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!cnic.matches("\\d{13}")) {
            JOptionPane.showMessageDialog(this, "CNIC must be exactly 13 digits.", "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        LocalDate parsedDob;
        try {
            parsedDob = LocalDate.parse(dob);
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Date of birth must be in YYYY-MM-DD format.", "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (citizen == null) citizen = new Citizen();
        citizen.setCnic(cnic);
        citizen.setFirstName(first);
        citizen.setLastName(last);
        citizen.setDateOfBirth(parsedDob);
        citizen.setGender((String) cbGender.getSelectedItem());
        CityCombo.applyTo(cbCity, citizen);
        citizen.setAddress(tfAddress.getText().trim());
        citizen.setPhone(tfPhone.getText().trim());
        citizen.setEmail(tfEmail.getText().trim());
        citizen.setActive(chkActive.isSelected());

        // Password — only required when adding new citizen via admin
        if (pfPassword != null && this.citizen.getId() == 0) {
            String pass    = new String(pfPassword.getPassword());
            String confirm = new String(pfConfirm.getPassword());
            if (pass.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Password is required.", "Validation Error", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (pass.length() < 6) {
                JOptionPane.showMessageDialog(this, "Password must be at least 6 characters.", "Validation Error", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (!pass.equals(confirm)) {
                JOptionPane.showMessageDialog(this, "Passwords do not match.", "Validation Error", JOptionPane.WARNING_MESSAGE);
                return;
            }
            String salt = DatabaseManager.generateSalt();      // unique salt per citizen
            citizen.setSalt(salt);
            citizen.setPasswordHash(DatabaseManager.hashPassword(pass, salt));
        }

        saved = true;
        dispose();
    }

    public boolean isSaved() { return saved; }
    public Citizen getCitizen() { return citizen; }
}
