package citizen.ui;

import citizen.dao.CitizenDAO;
import citizen.dao.ComplaintDAO;
import citizen.dao.LookupDAO;
import citizen.dao.NotificationDAO;
import citizen.model.Category;
import citizen.model.Citizen;
import citizen.model.Complaint;
import citizen.util.AppTheme;
import citizen.util.AttachmentService;
import citizen.util.DatabaseManager;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.*;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Dashboard for logged-in citizens.
 * Tabs: My Profile | Edit Profile | My Complaints | Track Complaint
 */
public class CitizenDashboardFrame extends JFrame {

    private Citizen citizen;
    private final CitizenDAO    citizenDAO    = new CitizenDAO();
    private final ComplaintDAO  complaintDAO  = new ComplaintDAO();

    // Edit-profile fields
    private JTextField     tfFirst, tfLast, tfPhone, tfAddress, tfDob;
    private JComboBox<String> cbGender;
    private JComboBox<citizen.model.City> cbCity;
    private JPasswordField pfOldPass, pfNewPass, pfConfPass;

    // Complaints table
    private JTable            compTable;
    private DefaultTableModel compModel;
    private List<Complaint>   myComplaints;

    // Submit complaint fields
    private JComboBox<Category> cbCategory;
    private JTextField        tfSubject;
    private JTextArea         taDescription;
    private final List<File>  pendingAttachments = new ArrayList<>();
    private DefaultTableModel attachmentModel;
    private JTable            attachmentTable;
    private JLabel            lblAttachmentSummary;

    // Tracking
    private JTextField tfTrackId;

    // Notifications
    private JTabbedPane       tabs;
    private int               notificationsTabIndex = -1;
    private JButton           notifBell;
    private JLabel            notifBadge;
    private NotificationPanel notifPanel;
    private javax.swing.Timer notifPollTimer;

    public CitizenDashboardFrame(Citizen citizen) {
        super("🏛  CMS – Citizen Dashboard  [" + citizen.getFullName() + "]");
        this.citizen = citizen;
        AppTheme.applyGlobalDefaults();
        buildUI();
        updateUnreadBadge();
        notifPollTimer = new javax.swing.Timer(30_000, e -> updateUnreadBadge());
        notifPollTimer.start();
        setSize(1000, 700);
        setMinimumSize(new Dimension(800, 600));
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent e) {
                int r = JOptionPane.showConfirmDialog(CitizenDashboardFrame.this,
                    "Logout and exit?", "Confirm", JOptionPane.YES_NO_OPTION);
                if (r == JOptionPane.YES_OPTION) {
                    stopNotifPolling();
                    DatabaseManager.closeConnection();
                    System.exit(0);
                }
            }
        });
        setLocationRelativeTo(null);
        setVisible(true);
    }

    @Override
    public void dispose() {
        stopNotifPolling();
        super.dispose();
    }

    private void stopNotifPolling() {
        if (notifPollTimer != null) notifPollTimer.stop();
    }

    /** Updates only the header unread badge; never reloads the full list. */
    private void updateUnreadBadge() {
        if (notifBadge == null) return;
        try {
            int n = new NotificationDAO().getUnreadCount(citizen.getId());
            notifBadge.setText(n > 99 ? "99+" : String.valueOf(n));
            notifBadge.setVisible(n > 0);
        } catch (Exception ignored) {
            // Keep the last known badge on a transient DB error (timer runs every 30s).
        }
    }

    private void buildUI() {
        getContentPane().setBackground(AppTheme.BG_MAIN);
        add(buildHeader(), BorderLayout.NORTH);

        tabs = new JTabbedPane(JTabbedPane.LEFT);
        tabs.setFont(AppTheme.FONT_BODY);
        tabs.addTab("👤  My Profile",       buildProfilePanel());
        tabs.addTab("✏  Edit Profile",       buildEditProfilePanel());
        tabs.addTab("📋  My Complaints",     buildComplaintsPanel());
        notifPanel = new NotificationPanel(citizen, this::updateUnreadBadge);
        notificationsTabIndex = tabs.getTabCount();
        tabs.addTab("🔔  Notifications",    notifPanel);
        tabs.addTab("➕  Submit Complaint",  buildSubmitComplaintPanel());
        tabs.addTab("🔍  Track Complaint",   buildTrackPanel());

        tabs.addChangeListener(e -> {
            if (tabs.getSelectedIndex() == notificationsTabIndex && notifPanel != null)
                notifPanel.refresh();
        });

        add(tabs, BorderLayout.CENTER);
    }

    // ── Header ────────────────────────────────────────────────────────────────
    private JPanel buildHeader() {
        JPanel hdr = new JPanel(new BorderLayout(16,0));
        hdr.setBackground(AppTheme.BG_HEADER);
        hdr.setBorder(new EmptyBorder(12,24,12,24));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        left.setBackground(AppTheme.BG_HEADER);
        // IDENTIX branding + welcome
        JPanel tb = new JPanel();
        tb.setLayout(new BoxLayout(tb, BoxLayout.Y_AXIS));
        tb.setBackground(AppTheme.BG_HEADER);
        JLabel brandLbl = new JLabel("IDENTIX");
        brandLbl.setFont(new Font("Segoe UI", Font.BOLD, 22));
        brandLbl.setForeground(Color.WHITE);
        JLabel brandSub = new JLabel("GOVERNMENT CITIZEN SERVICES");
        brandSub.setFont(new Font("Segoe UI", Font.BOLD, 8));
        brandSub.setForeground(new Color(255,255,255,160));
        JLabel t1 = new JLabel("Welcome, " + citizen.getFullName());
        t1.setFont(new Font("Segoe UI", Font.BOLD, 13));
        t1.setForeground(new Color(0x0E9F6E));
        JLabel t2 = new JLabel("CNIC: " + citizen.getCnic() + "  |  " + citizen.getEmail());
        t2.setFont(AppTheme.FONT_SMALL);
        t2.setForeground(new Color(255,255,255,160));
        tb.add(brandLbl);
        tb.add(brandSub);
        tb.add(Box.createVerticalStrut(4));
        tb.add(t1);
        tb.add(t2);
        left.add(tb);
        hdr.add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 0));
        right.setBackground(AppTheme.BG_HEADER);

        // Notification bell + unread badge
        notifBell = new JButton("\uD83D\uDD14");
        notifBell.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 18));
        notifBell.setForeground(Color.WHITE);
        notifBell.setBackground(AppTheme.BG_HEADER);
        notifBell.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
        notifBell.setFocusPainted(false);
        notifBell.setContentAreaFilled(false);
        notifBell.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        notifBell.setToolTipText("Notifications");
        notifBell.addActionListener(e -> {
            if (tabs != null && notificationsTabIndex >= 0)
                tabs.setSelectedIndex(notificationsTabIndex);
        });

        notifBadge = new JLabel("0", SwingConstants.CENTER);
        notifBadge.setOpaque(true);
        notifBadge.setBackground(AppTheme.DANGER);
        notifBadge.setForeground(Color.WHITE);
        notifBadge.setFont(AppTheme.FONT_SMALL.deriveFont(Font.BOLD));
        notifBadge.setBorder(new EmptyBorder(1, 6, 1, 6));
        notifBadge.setVisible(false);

        JPanel bellBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        bellBox.setBackground(AppTheme.BG_HEADER);
        bellBox.add(notifBell);
        bellBox.add(notifBadge);
        right.add(bellBox);

        JLabel clock = new JLabel();
        clock.setFont(AppTheme.FONT_BODY);
        clock.setForeground(new Color(255,255,255,200));
        new javax.swing.Timer(1000, e -> clock.setText(
            java.time.LocalDateTime.now().format(
                java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy  HH:mm:ss"))
        )).start();
        JButton btnLogout = AppTheme.dangerButton("⏻  Logout");
        btnLogout.addActionListener(e -> { stopNotifPolling(); dispose(); new LoginFrame(); });
        right.add(clock); right.add(btnLogout);
        hdr.add(right, BorderLayout.EAST);
        return hdr;
    }

    // ── Tab 1: My Profile ────────────────────────────────────────────────────
    private JPanel buildProfilePanel() {
        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(AppTheme.BG_CARD);
        card.setBorder(new EmptyBorder(24, 32, 24, 32));

        JPanel grid = new JPanel(new GridLayout(0, 2, 12, 10));
        grid.setBackground(AppTheme.BG_CARD);

        addField(grid, "Full Name",      citizen.getFullName());
        addField(grid, "CNIC",           citizen.getCnic());
        addField(grid, "Email",          citizen.getEmail());
        addField(grid, "Phone",          citizen.getPhone());
        addField(grid, "Gender",         citizen.getGender());
        addField(grid, "Date of Birth",  citizen.getDateOfBirth() != null ? citizen.getDateOfBirth().toString() : "");
        addField(grid, "Address",        citizen.getAddress());
        addField(grid, "City",           citizen.getCity());
        addField(grid, "Province",       citizen.getProvince());
        addField(grid, "Registered On",  citizen.getRegisteredDate());

        card.add(grid);
        JScrollPane sp = new JScrollPane(card); sp.setBorder(null);
        JPanel wrap = new JPanel(new BorderLayout()); wrap.setBackground(AppTheme.BG_MAIN);
        wrap.setBorder(new EmptyBorder(16,24,16,24));
        wrap.add(sp);
        return wrap;
    }

    private void addField(JPanel p, String key, String val) {
        JLabel k = new JLabel(key + ":"); k.setFont(AppTheme.FONT_SUBTITLE);
        k.setForeground(AppTheme.PRIMARY);
        JLabel v = new JLabel(val != null ? val : "");
        v.setFont(AppTheme.FONT_BODY);
        p.add(k); p.add(v);
    }

    // ── Tab 2: Edit Profile ──────────────────────────────────────────────────
    private JScrollPane buildEditProfilePanel() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(AppTheme.BG_CARD);
        form.setBorder(new EmptyBorder(20, 32, 20, 32));

        tfFirst   = tf(citizen.getFirstName());
        tfLast    = tf(citizen.getLastName());
        tfPhone   = tf(citizen.getPhone());
        tfAddress = tf(citizen.getAddress());
        tfDob     = tf(citizen.getDateOfBirth() != null ? citizen.getDateOfBirth().toString() : "");

        cbGender    = combo(citizen.getGender(),    "Male","Female","Other");
        cbCity      = CityCombo.create(citizen.getCity(), citizen.getProvince());

        pfOldPass  = new JPasswordField(20);
        pfNewPass  = new JPasswordField(20);
        pfConfPass = new JPasswordField(20);

        int r = 0;
        r = addFormSection(form, "Personal Info", r);
        r = addFormRow(form, "First Name",    tfFirst,      r);
        r = addFormRow(form, "Last Name",     tfLast,       r);
        r = addFormRow(form, "Date of Birth (YYYY-MM-DD)", tfDob, r);
        r = addFormRow(form, "Gender",        cbGender,     r);

        r = addFormSection(form, "Contact Info", r);
        r = addFormRow(form, "Phone",         tfPhone,      r);
        r = addFormRow(form, "Address",       tfAddress,    r);
        r = addFormRow(form, "City (province auto)", cbCity, r);

        r = addFormSection(form, "Change Password (leave blank to keep current)", r);
        r = addFormRow(form, "Current Password", pfOldPass, r);
        r = addFormRow(form, "New Password",     pfNewPass, r);
        r = addFormRow(form, "Confirm New",      pfConfPass,r);

        JButton btnSave = AppTheme.accentButton("💾  Save Changes");
        btnSave.setPreferredSize(new Dimension(200, 38));
        btnSave.addActionListener(e -> doSaveProfile());

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = r; gc.gridwidth = 2;
        gc.insets = new Insets(20, 0, 8, 0);
        form.add(btnSave, gc);

        JScrollPane sp = new JScrollPane(form); sp.setBorder(null);
        return sp;
    }

    private void doSaveProfile() {
        citizen.setFirstName(tfFirst.getText().trim());
        citizen.setLastName (tfLast.getText().trim());
        citizen.setPhone    (tfPhone.getText().trim());
        citizen.setAddress  (tfAddress.getText().trim());
        citizen.setGender   ((String) cbGender.getSelectedItem());
        CityCombo.applyTo(cbCity, citizen);
        try {
            if (!tfDob.getText().trim().isEmpty())
                citizen.setDateOfBirth(LocalDate.parse(tfDob.getText().trim()));
        } catch (DateTimeParseException ignored) {}

        try {
            citizenDAO.updateCitizen(citizen);

            // Password change
            String oldP = new String(pfOldPass.getPassword());
            String newP = new String(pfNewPass.getPassword());
            String conP = new String(pfConfPass.getPassword());
            if (!oldP.isEmpty() || !newP.isEmpty()) {
                if (!DatabaseManager.verifyPassword(oldP, citizen.getSalt(), citizen.getPasswordHash())) {
                    warn("Current password is incorrect."); return;
                }
                if (newP.length() < 6) { warn("New password must be at least 6 characters."); return; }
                if (!newP.equals(conP)) { warn("New passwords do not match."); return; }
                String newSalt = DatabaseManager.generateSalt();      // fresh salt on every change
                String newHash = DatabaseManager.hashPassword(newP, newSalt);
                citizenDAO.updatePassword(citizen.getId(), newSalt, newHash);
                citizen.setSalt(newSalt);
                citizen.setPasswordHash(newHash);
                pfOldPass.setText(""); pfNewPass.setText(""); pfConfPass.setText("");
            }

            JOptionPane.showMessageDialog(this, "Profile updated successfully!", "Saved",
                JOptionPane.INFORMATION_MESSAGE);
            setTitle("IDENTIX – Citizen Portal  [" + citizen.getFullName() + "]");
        } catch (Exception ex) {
            error("Save failed: " + ex.getMessage());
        }
    }

    // ── Tab 3: My Complaints ─────────────────────────────────────────────────
    private JPanel buildComplaintsPanel() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(AppTheme.BG_MAIN);

        // Toolbar
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 8));
        bar.setBackground(AppTheme.BG_CARD);
        bar.setBorder(BorderFactory.createMatteBorder(0,0,1,0, AppTheme.BORDER));
        JButton btnRefresh = AppTheme.primaryButton("🔄 Refresh");
        JButton btnDetail  = AppTheme.primaryButton("👁 View Detail");
        btnRefresh.addActionListener(e -> loadMyComplaints());
        btnDetail.addActionListener (e -> viewMyComplaintDetail());
        bar.add(btnRefresh); bar.add(btnDetail);
        p.add(bar, BorderLayout.NORTH);

        // Table
        String[] cols = {"Tracking ID","Category","Subject","Status","Submitted","Last Updated"};
        compModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        compTable = new JTable(compModel);
        compTable.setRowHeight(28);
        compTable.setFont(AppTheme.FONT_TABLE_CELL);
        compTable.getTableHeader().setFont(AppTheme.FONT_TABLE_HDR);
        compTable.getTableHeader().setBackground(new java.awt.Color(0xDDE6EF));
        compTable.getTableHeader().setForeground(AppTheme.TEXT_PRIMARY);

        // Status color
        compTable.getColumnModel().getColumn(3).setCellRenderer(new DefaultTableCellRenderer() {
            public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean f, int row, int col) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, f, row, col);
                String s = v == null ? "" : v.toString();
                l.setOpaque(true);
                switch (s) {
                    case "Pending":      l.setBackground(new Color(0xFFF3CD)); l.setForeground(new Color(0x856404)); break;
                    case "In Progress":  l.setBackground(new Color(0xCCE5FF)); l.setForeground(new Color(0x004085)); break;
                    case "Resolved":     l.setBackground(new Color(0xD4EDDA)); l.setForeground(new Color(0x155724)); break;
                    case "Rejected":     l.setBackground(new Color(0xF8D7DA)); l.setForeground(new Color(0x721C24)); break;
                    default:             l.setBackground(Color.WHITE); l.setForeground(Color.BLACK);
                }
                if (sel) { l.setBackground(AppTheme.PRIMARY_LIGHT); l.setForeground(Color.WHITE); }
                return l;
            }
        });

        p.add(new JScrollPane(compTable), BorderLayout.CENTER);
        loadMyComplaints();
        return p;
    }

    private void loadMyComplaints() {
        compModel.setRowCount(0);
        try {
            myComplaints = complaintDAO.getComplaintsByCitizen(citizen.getId());
            java.time.format.DateTimeFormatter fmt =
                java.time.format.DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
            for (Complaint c : myComplaints) {
                compModel.addRow(new Object[]{
                    c.getTrackingId(), c.getCategory(), c.getSubject(), c.getStatus(),
                    c.getSubmittedAt() != null ? c.getSubmittedAt().format(fmt) : "",
                    c.getUpdatedAt()   != null ? c.getUpdatedAt().format(fmt)   : ""
                });
            }
        } catch (Exception ex) {
            error("Error loading complaints: " + ex.getMessage());
        }
    }

    private void viewMyComplaintDetail() {
        int row = compTable.getSelectedRow();
        if (row < 0) { warn("Select a complaint first."); return; }
        Complaint c = myComplaints.get(row);
        showComplaintDetail(c);
    }

    // ── Tab 4: Submit Complaint ───────────────────────────────────────────────
    private JScrollPane buildSubmitComplaintPanel() {
        JPanel wrap = new JPanel(new GridBagLayout());
        wrap.setBackground(AppTheme.BG_MAIN);

        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(AppTheme.BG_CARD);
        card.setBorder(new CompoundBorder(
            new LineBorder(AppTheme.BORDER), new EmptyBorder(24, 32, 24, 32)));

        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(8,8,8,8); gc.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel("Submit a New Complaint");
        title.setFont(AppTheme.FONT_TITLE); title.setForeground(AppTheme.PRIMARY);
        gc.gridx=0; gc.gridy=0; gc.gridwidth=2; card.add(title, gc); gc.gridwidth=1;

        // Category
        gc.gridy=1; gc.gridx=0;
        card.add(lbl("Category:"), gc);
        cbCategory = new JComboBox<>();
        try {                                   // categories come from the database
            for (Category cat : new LookupDAO().getCategories()) cbCategory.addItem(cat);
        } catch (Exception ex) {
            error("Could not load categories: " + ex.getMessage());
        }
        cbCategory.setFont(AppTheme.FONT_BODY);
        cbCategory.setPreferredSize(new Dimension(300, 30));
        gc.gridx=1; card.add(cbCategory, gc);

        // Subject
        gc.gridy=2; gc.gridx=0; card.add(lbl("Subject:"), gc);
        tfSubject = new JTextField(30);
        tfSubject.setFont(AppTheme.FONT_BODY);
        gc.gridx=1; card.add(tfSubject, gc);

        // Description
        gc.gridy=3; gc.gridx=0; gc.anchor=GridBagConstraints.NORTHWEST;
        card.add(lbl("Description:"), gc); gc.anchor=GridBagConstraints.WEST;
        taDescription = new JTextArea(5, 30);
        taDescription.setFont(AppTheme.FONT_BODY);
        taDescription.setLineWrap(true); taDescription.setWrapStyleWord(true);
        JScrollPane sp = new JScrollPane(taDescription);
        sp.setPreferredSize(new Dimension(300, 100));
        gc.gridx=1; card.add(sp, gc);

        // Attachments (optional)
        gc.gridy=4; gc.gridx=0; gc.anchor=GridBagConstraints.NORTHWEST;
        card.add(lbl("Attachments (optional):"), gc); gc.anchor=GridBagConstraints.WEST;
        gc.gridx=1; card.add(buildAttachmentSection(), gc);

        // Submit button
        JButton btn = AppTheme.accentButton("📤  Submit Complaint");
        btn.setPreferredSize(new Dimension(220, 40));
        btn.addActionListener(e -> doSubmitComplaint());
        gc.gridy=5; gc.gridx=0; gc.gridwidth=2; gc.anchor=GridBagConstraints.CENTER;
        gc.insets=new Insets(16,8,8,8);
        card.add(btn, gc);

        wrap.add(card);
        JScrollPane scroll = new JScrollPane(wrap);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(AppTheme.BG_MAIN);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    /** Attachment picker/table shown on the Submit Complaint tab. */
    private JPanel buildAttachmentSection() {
        JPanel box = new JPanel(new BorderLayout(0, 6));
        box.setBackground(AppTheme.BG_CARD);

        JLabel hint = new JLabel("<html>JPG, JPEG, PNG up to 5 MB each &middot; MP4 up to 25 MB<br>"
                + "Maximum 5 files and 50 MB in total.</html>");
        hint.setFont(AppTheme.FONT_SMALL);
        hint.setForeground(AppTheme.TEXT_SECONDARY);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.setBackground(AppTheme.BG_CARD);
        JButton btnAdd = AppTheme.primaryButton("📎  Add Images / Videos");
        JButton btnRemove = AppTheme.primaryButton("✖  Remove Selected");
        btnAdd.addActionListener(e -> chooseAttachments());
        btnRemove.addActionListener(e -> removeSelectedAttachment());
        buttons.add(btnAdd);
        buttons.add(btnRemove);

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.setBackground(AppTheme.BG_CARD);
        top.add(hint, BorderLayout.NORTH);
        top.add(buttons, BorderLayout.SOUTH);

        attachmentModel = new DefaultTableModel(
                new String[]{"File name", "Type", "Size"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        attachmentTable = new JTable(attachmentModel);
        attachmentTable.setRowHeight(24);
        attachmentTable.setFont(AppTheme.FONT_TABLE_CELL);
        attachmentTable.getTableHeader().setFont(AppTheme.FONT_TABLE_HDR);
        attachmentTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        attachmentTable.getColumnModel().getColumn(0).setPreferredWidth(220);
        attachmentTable.getColumnModel().getColumn(1).setPreferredWidth(60);
        attachmentTable.getColumnModel().getColumn(2).setPreferredWidth(70);
        JScrollPane tableScroll = new JScrollPane(attachmentTable);
        tableScroll.setPreferredSize(new Dimension(340, 96));

        lblAttachmentSummary = new JLabel();
        lblAttachmentSummary.setFont(AppTheme.FONT_SMALL);
        lblAttachmentSummary.setForeground(AppTheme.TEXT_SECONDARY);
        refreshAttachmentTable();

        box.add(top, BorderLayout.NORTH);
        box.add(tableScroll, BorderLayout.CENTER);
        box.add(lblAttachmentSummary, BorderLayout.SOUTH);
        return box;
    }

    private void chooseAttachments() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select complaint attachments");
        chooser.setMultiSelectionEnabled(true);
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Images and videos (*.jpg, *.jpeg, *.png, *.mp4)",
                "jpg", "jpeg", "png", "mp4"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File[] chosen = chooser.getSelectedFiles();
        if (chosen == null || chosen.length == 0) return;

        String invalid = AttachmentService.validateSelection(
                pendingAttachments, Arrays.asList(chosen));
        if (invalid != null) { warn(invalid); return; }

        pendingAttachments.addAll(Arrays.asList(chosen));
        refreshAttachmentTable();
    }

    private void removeSelectedAttachment() {
        int row = attachmentTable.getSelectedRow();
        if (row < 0) { warn("Select an attachment to remove."); return; }
        pendingAttachments.remove(row);
        refreshAttachmentTable();
    }

    private void refreshAttachmentTable() {
        if (attachmentModel == null) return;
        attachmentModel.setRowCount(0);
        for (File f : pendingAttachments) {
            attachmentModel.addRow(new Object[]{
                f.getName(),
                AttachmentService.displayType(f),
                AttachmentService.formatSize(f.length())
            });
        }
        lblAttachmentSummary.setText(pendingAttachments.size() + " / "
                + AttachmentService.MAX_FILES + " files  ·  "
                + AttachmentService.formatSize(AttachmentService.totalBytes(pendingAttachments))
                + " / " + AttachmentService.formatSize(AttachmentService.MAX_TOTAL_BYTES));
    }

    private void doSubmitComplaint() {
        String subj = tfSubject.getText().trim();
        String desc = taDescription.getText().trim();
        if (subj.isEmpty() || desc.isEmpty()) {
            warn("Please fill in subject and description."); return;
        }
        Complaint c = new Complaint();
        c.setCitizenId  (citizen.getId());
        Category sel = (Category) cbCategory.getSelectedItem();
        if (sel == null) { warn("Please choose a category."); return; }
        c.setCategoryId (sel.getId());
        c.setSubject    (subj);
        c.setDescription(desc);
        try {
            String tid = complaintDAO.submitComplaint(c, new ArrayList<>(pendingAttachments));
            JOptionPane.showMessageDialog(this,
                "Complaint submitted!\n\nYour Tracking ID:  " + tid +
                "\n\nSave this ID to track your complaint status.",
                "Submitted Successfully", JOptionPane.INFORMATION_MESSAGE);
            tfSubject.setText("");
            taDescription.setText("");
            pendingAttachments.clear();
            refreshAttachmentTable();
            loadMyComplaints();
            if (notifPanel != null) notifPanel.refresh();
            updateUnreadBadge();
        } catch (Exception ex) {
            error("Submission failed: " + ex.getMessage());
        }
    }

    // ── Tab 5: Track Complaint ───────────────────────────────────────────────
    private JPanel buildTrackPanel() {
        JPanel wrap = new JPanel(new GridBagLayout());
        wrap.setBackground(AppTheme.BG_MAIN);

        JPanel card = new JPanel(new GridBagLayout());
        card.setBackground(AppTheme.BG_CARD);
        card.setBorder(new CompoundBorder(
            new LineBorder(AppTheme.BORDER), new EmptyBorder(28, 36, 28, 36)));

        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(10,8,10,8); gc.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel("🔍  Track Your Complaint");
        title.setFont(AppTheme.FONT_TITLE); title.setForeground(AppTheme.PRIMARY);
        gc.gridx=0; gc.gridy=0; gc.gridwidth=3; card.add(title, gc); gc.gridwidth=1;

        gc.gridy=1; gc.gridx=0; card.add(lbl("Tracking ID:"), gc);
        tfTrackId = new JTextField(20);
        tfTrackId.setFont(AppTheme.FONT_BODY);
        tfTrackId.setPreferredSize(new Dimension(220, 32));
        gc.gridx=1; card.add(tfTrackId, gc);

        JButton btnTrack = AppTheme.primaryButton("Track");
        btnTrack.addActionListener(e -> doTrack());
        gc.gridx=2; card.add(btnTrack, gc);

        tfTrackId.addActionListener(e -> doTrack());

        wrap.add(card);
        return wrap;
    }

    private void doTrack() {
        String tid = tfTrackId.getText().trim().toUpperCase();
        if (tid.isEmpty()) { warn("Enter a tracking ID."); return; }
        try {
            Complaint c = complaintDAO.getByTrackingId(tid);
            if (c == null || c.getCitizenId() != citizen.getId()) {   // citizens see only their own
                warn("No complaint of yours found with Tracking ID: " + tid);
            } else {
                showComplaintDetail(c);
            }
        } catch (Exception ex) {
            error("Track failed: " + ex.getMessage());
        }
    }

    private void showComplaintDetail(Complaint c) {
        java.time.format.DateTimeFormatter fmt =
            java.time.format.DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
        JPanel p = new JPanel(new GridLayout(0, 2, 10, 8));
        p.setBackground(AppTheme.BG_CARD);
        addDetailRow(p, "Tracking ID",    c.getTrackingId());
        addDetailRow(p, "Department",     c.getDepartmentName());
        addDetailRow(p, "Category",       c.getCategory());
        addDetailRow(p, "Subject",        c.getSubject());
        addDetailRow(p, "Status",         c.getStatus());
        addDetailRow(p, "Submitted",      c.getSubmittedAt() != null ? c.getSubmittedAt().format(fmt) : "");
        addDetailRow(p, "Last Updated",   c.getUpdatedAt()   != null ? c.getUpdatedAt().format(fmt)   : "");
        addDetailRow(p, "Handled by",     c.getAssignedAdminName() != null ? c.getAssignedAdminName() : "(not assigned yet)");
        addDetailRow(p, "Admin Remarks",  c.getAdminRemarks() != null ? c.getAdminRemarks() : "(none yet)");

        JTextArea ta = new JTextArea(c.getDescription(), 4, 40);
        ta.setLineWrap(true); ta.setWrapStyleWord(true); ta.setEditable(false);
        ta.setFont(AppTheme.FONT_BODY);

        JPanel full = new JPanel(new BorderLayout(0, 8));
        full.add(p, BorderLayout.NORTH);
        full.add(new JLabel("Description:"), BorderLayout.CENTER);
        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.add(new JScrollPane(ta), BorderLayout.NORTH);
        south.add(new JLabel("Status timeline:"), BorderLayout.CENTER);
        try {
            south.add(HistoryTable.build(complaintDAO.getHistory(c.getId())), BorderLayout.SOUTH);
        } catch (Exception ex) {
            south.add(new JLabel("Could not load history: " + ex.getMessage()), BorderLayout.SOUTH);
        }
        full.add(south, BorderLayout.SOUTH);

        JOptionPane.showMessageDialog(this, full,
            "Complaint: " + c.getTrackingId() + "  [" + c.getStatus() + "]",
            JOptionPane.INFORMATION_MESSAGE);
    }

    private void addDetailRow(JPanel p, String key, String val) {
        JLabel k = new JLabel(key + ":"); k.setFont(AppTheme.FONT_SUBTITLE); k.setForeground(AppTheme.PRIMARY);
        JLabel v = new JLabel(val != null ? val : ""); v.setFont(AppTheme.FONT_BODY);
        p.add(k); p.add(v);
    }

    // ── Form helpers ─────────────────────────────────────────────────────────
    private int addFormSection(JPanel p, String title, int row) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx=0; gc.gridy=row; gc.gridwidth=2; gc.anchor=GridBagConstraints.WEST;
        gc.insets=new Insets(14,4,2,4);
        JLabel lbl = new JLabel(title);
        lbl.setFont(AppTheme.FONT_SUBTITLE); lbl.setForeground(AppTheme.PRIMARY);
        lbl.setBorder(BorderFactory.createMatteBorder(0,0,1,0,AppTheme.BORDER));
        lbl.setPreferredSize(new Dimension(450,24));
        p.add(lbl, gc);
        return row+1;
    }

    private int addFormRow(JPanel p, String label, JComponent field, int row) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets=new Insets(4,4,4,4); gc.anchor=GridBagConstraints.WEST;
        gc.gridx=0; gc.gridy=row;
        JLabel lbl = new JLabel(label + ":"); lbl.setFont(AppTheme.FONT_BODY);
        lbl.setPreferredSize(new Dimension(200,26));
        p.add(lbl, gc);
        gc.gridx=1; gc.fill=GridBagConstraints.HORIZONTAL;
        field.setFont(AppTheme.FONT_BODY);
        field.setPreferredSize(new Dimension(280,30));
        p.add(field, gc);
        return row+1;
    }

    private JTextField tf(String val) {
        JTextField f = new JTextField(val != null ? val : "", 20);
        f.setFont(AppTheme.FONT_BODY); return f;
    }

    private JComboBox<String> combo(String selected, String... items) {
        JComboBox<String> cb = new JComboBox<>(items);
        cb.setFont(AppTheme.FONT_BODY);
        if (selected != null) cb.setSelectedItem(selected);
        return cb;
    }

    private JLabel lbl(String text) {
        JLabel l = new JLabel(text); l.setFont(AppTheme.FONT_BODY); return l;
    }

    private void warn (String msg) { JOptionPane.showMessageDialog(this, msg, "Warning", JOptionPane.WARNING_MESSAGE); }
    private void error(String msg) { JOptionPane.showMessageDialog(this, msg, "Error",   JOptionPane.ERROR_MESSAGE); }
}
