package citizen.ui;

import citizen.dao.AttachmentDAO;
import citizen.dao.ComplaintDAO;
import citizen.model.Complaint;
import citizen.model.ComplaintAttachment;
import citizen.util.AppTheme;
import citizen.util.AttachmentService;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Admin panel tab: view all citizen complaints, update status, add remarks.
 */
public class AdminComplaintsPanel extends JPanel {

    private final ComplaintDAO dao = new ComplaintDAO();
    private final AttachmentDAO attachmentDAO = new AttachmentDAO();
    private final citizen.model.Admin admin;

    private JTable             table;
    private DefaultTableModel  model;
    private JComboBox<String>  cbFilter;
    private JLabel             lblSummary;

    private static final String[] COLS = {
        "Tracking ID", "Citizen", "Category", "Subject", "Status", "Submitted", "Department"
    };

    public AdminComplaintsPanel(citizen.model.Admin admin) {
        this.admin = admin;
        setLayout(new BorderLayout(0, 0));
        setBackground(AppTheme.BG_MAIN);
        buildUI();
        loadComplaints(null);
    }

    private void buildUI() {
        add(buildToolbar(), BorderLayout.NORTH);
        add(buildTable(),   BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);
    }

    // ── Toolbar ───────────────────────────────────────────────────────────────
    private JPanel buildToolbar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(AppTheme.BG_CARD);
        bar.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0,0,1,0, AppTheme.BORDER),
            new EmptyBorder(10,16,10,16)));

        // Filter by status
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setBackground(AppTheme.BG_CARD);
        JLabel lbl = new JLabel("Filter by Status:");
        lbl.setFont(AppTheme.FONT_BODY);
        cbFilter = new JComboBox<>(new String[]{"All","Pending","In Progress","Resolved","Rejected"});
        cbFilter.setFont(AppTheme.FONT_BODY);
        cbFilter.addActionListener(e -> {
            String sel = (String) cbFilter.getSelectedItem();
            loadComplaints("All".equals(sel) ? null : sel);
        });

        JButton btnRefresh = AppTheme.primaryButton("🔄 Refresh");
        btnRefresh.addActionListener(e -> {
            String sel = (String) cbFilter.getSelectedItem();
            loadComplaints("All".equals(sel) ? null : sel);
        });

        left.add(lbl); left.add(cbFilter); left.add(btnRefresh);
        bar.add(left, BorderLayout.WEST);

        // Action buttons
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setBackground(AppTheme.BG_CARD);

        JButton btnView    = AppTheme.primaryButton("👁 View Detail");
        JButton btnApprove = AppTheme.accentButton("✔ Mark Resolved");
        JButton btnReview  = AppTheme.primaryButton("🔧 In Progress");
        JButton btnReject  = AppTheme.dangerButton("✖ Reject");

        btnView.addActionListener   (e -> viewDetail());
        btnApprove.addActionListener(e -> updateStatus("Resolved"));
        btnReview.addActionListener (e -> updateStatus("In Progress"));
        btnReject.addActionListener (e -> updateStatus("Rejected"));

        right.add(btnView); right.add(btnReview);
        right.add(btnApprove); right.add(btnReject);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    // ── Table ─────────────────────────────────────────────────────────────────
    private JScrollPane buildTable() {
        model = new DefaultTableModel(COLS, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        table.setRowHeight(28);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFont(AppTheme.FONT_TABLE_CELL);
        table.getTableHeader().setFont(AppTheme.FONT_TABLE_HDR);
        table.getTableHeader().setBackground(new java.awt.Color(0xDDE6EF));
        table.getTableHeader().setForeground(AppTheme.TEXT_PRIMARY);

        // Status column color renderer
        table.getColumnModel().getColumn(4).setCellRenderer(new DefaultTableCellRenderer() {
            public Component getTableCellRendererComponent(JTable t, Object val,
                    boolean sel, boolean foc, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, sel, foc, row, col);
                String s = val == null ? "" : val.toString();
                lbl.setOpaque(true);
                switch (s) {
                    case "Pending":      lbl.setBackground(new Color(0xFFF3CD)); lbl.setForeground(new Color(0x856404)); break;
                    case "In Progress":  lbl.setBackground(new Color(0xCCE5FF)); lbl.setForeground(new Color(0x004085)); break;
                    case "Resolved":     lbl.setBackground(new Color(0xD4EDDA)); lbl.setForeground(new Color(0x155724)); break;
                    case "Rejected":     lbl.setBackground(new Color(0xF8D7DA)); lbl.setForeground(new Color(0x721C24)); break;
                    default:             lbl.setBackground(Color.WHITE); lbl.setForeground(Color.BLACK);
                }
                if (sel) { lbl.setBackground(AppTheme.PRIMARY_LIGHT); lbl.setForeground(Color.WHITE); }
                return lbl;
            }
        });

        // Column widths
        int[] widths = {140,140,130,200,100,130,140};
        for (int i = 0; i < widths.length; i++)
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

        table.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) viewDetail();
            }
        });

        return new JScrollPane(table);
    }

    private JPanel buildStatusBar() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT));
        p.setBackground(AppTheme.BG_CARD);
        p.setBorder(BorderFactory.createMatteBorder(1,0,0,0, AppTheme.BORDER));
        lblSummary = new JLabel("Loading...");
        lblSummary.setFont(AppTheme.FONT_SMALL);
        lblSummary.setForeground(AppTheme.TEXT_SECONDARY);
        p.add(lblSummary);
        return p;
    }

    // ── Data loading ─────────────────────────────────────────────────────────
    private java.util.List<Complaint> currentList = new java.util.ArrayList<>();

    private void loadComplaints(String statusFilter) {
        model.setRowCount(0);
        currentList.clear();
        try {
            List<Complaint> list = statusFilter == null
                ? dao.getAllComplaints(admin)
                : dao.getComplaintsByStatus(admin, statusFilter);
            currentList.addAll(list);
            for (Complaint c : list) {
                model.addRow(new Object[]{
                    c.getTrackingId(),
                    c.getCitizenName(),
                    c.getCategory(),
                    c.getSubject(),
                    c.getStatus(),
                    c.getSubmittedAt() != null
                        ? c.getSubmittedAt().format(
                            java.time.format.DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm"))
                        : "",
                    c.getDepartmentName()
                });
            }
            // Summary counts
            Map<String,Integer> counts = dao.getStatusCounts(admin);
            lblSummary.setText(String.format(
                "Total: %d   |   Pending: %d   |   In Progress: %d   |   Resolved: %d   |   Rejected: %d",
                list.size(),
                counts.getOrDefault("Pending",0),
                counts.getOrDefault("In Progress",0),
                counts.getOrDefault("Resolved",0),
                counts.getOrDefault("Rejected",0)));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error loading complaints:\n" + ex.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ── Actions ───────────────────────────────────────────────────────────────
    private Complaint getSelected() {
        int row = table.getSelectedRow();
        if (row < 0) { warn("Please select a complaint first."); return null; }
        return currentList.get(row);
    }

    private void viewDetail() {
        Complaint c = getSelected();
        if (c == null) return;

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(AppTheme.BG_CARD);
        body.setBorder(new EmptyBorder(8, 8, 8, 8));

        JPanel p = new JPanel(new GridLayout(0, 2, 8, 6));
        p.setBackground(AppTheme.BG_CARD);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        addDetail(p, "Tracking ID",   c.getTrackingId());
        addDetail(p, "Citizen",       c.getCitizenName());
        addDetail(p, "Department",    c.getDepartmentName());
        addDetail(p, "Category",      c.getCategory());
        addDetail(p, "Status",        c.getStatus());
        addDetail(p, "Subject",       c.getSubject());
        addDetail(p, "Submitted",     c.getSubmittedAt() != null ? c.getSubmittedAt().toString() : "");
        addDetail(p, "Handled by",    c.getAssignedAdminName() != null ? c.getAssignedAdminName() : "(unassigned)");
        addDetail(p, "Admin Remarks", c.getAdminRemarks() != null ? c.getAdminRemarks() : "(none)");
        body.add(p);

        body.add(Box.createVerticalStrut(10));
        body.add(sectionLabel("Description:"));
        JTextArea desc = new JTextArea(c.getDescription(), 5, 40);
        desc.setLineWrap(true); desc.setWrapStyleWord(true); desc.setEditable(false);
        desc.setFont(AppTheme.FONT_BODY);
        JScrollPane descScroll = new JScrollPane(desc);
        descScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        descScroll.setPreferredSize(new Dimension(820, 110));
        descScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
        body.add(descScroll);

        body.add(Box.createVerticalStrut(10));
        body.add(sectionLabel("Attachments:"));
        body.add(buildAttachmentsPanel(c));

        body.add(Box.createVerticalStrut(10));
        body.add(sectionLabel("Status history (audit log):"));
        try {
            JComponent history = HistoryTable.build(dao.getHistory(c.getId()));
            history.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(history);
        } catch (Exception ex) {
            JLabel err = new JLabel("Could not load history: " + ex.getMessage());
            err.setFont(AppTheme.FONT_SMALL);
            err.setAlignmentX(Component.LEFT_ALIGNMENT);
            body.add(err);
        }

        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(AppTheme.BG_CARD);
        scroll.setPreferredSize(new Dimension(900, 580));

        JOptionPane.showMessageDialog(this, scroll, "Complaint Detail – " + c.getTrackingId(),
            JOptionPane.INFORMATION_MESSAGE);
    }

    private JLabel sectionLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(AppTheme.FONT_SUBTITLE);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    /** Attachment table + open/preview controls for the detail dialog. */
    private JPanel buildAttachmentsPanel(Complaint c) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBackground(AppTheme.BG_CARD);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 190));
        panel.setPreferredSize(new Dimension(820, 180));

        List<ComplaintAttachment> loaded = new ArrayList<>();
        String loadError = null;
        try {
            loaded = attachmentDAO.getForComplaint(admin, c.getId());
        } catch (Exception ex) {
            loadError = ex.getMessage();
        }
        final List<ComplaintAttachment> attachments = loaded;

        if (loadError != null) {
            JLabel err = new JLabel("Could not load attachments: " + loadError);
            err.setFont(AppTheme.FONT_SMALL);
            err.setForeground(AppTheme.DANGER);
            panel.add(err, BorderLayout.NORTH);
            return panel;
        }

        if (attachments.isEmpty()) {
            JLabel none = new JLabel("No attachments for this complaint.");
            none.setFont(AppTheme.FONT_BODY);
            none.setForeground(AppTheme.TEXT_SECONDARY);
            panel.add(none, BorderLayout.NORTH);
            return panel;
        }

        DefaultTableModel model = new DefaultTableModel(
                new String[]{"File name", "Type", "Size", "Uploaded"}, 0) {
            @Override public boolean isCellEditable(int r, int col) { return false; }
        };
        java.time.format.DateTimeFormatter fmt =
            java.time.format.DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
        for (ComplaintAttachment a : attachments) {
            model.addRow(new Object[]{
                a.getFileName(),
                a.getDisplayType(),
                AttachmentService.formatSize(a.getFileSize()),
                a.getUploadedAt() != null ? a.getUploadedAt().format(fmt) : ""
            });
        }

        JTable table = new JTable(model);
        table.setRowHeight(24);
        table.setFont(AppTheme.FONT_TABLE_CELL);
        table.getTableHeader().setFont(AppTheme.FONT_TABLE_HDR);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setPreferredWidth(260);
        table.getColumnModel().getColumn(1).setPreferredWidth(70);
        table.getColumnModel().getColumn(2).setPreferredWidth(90);
        table.getColumnModel().getColumn(3).setPreferredWidth(130);
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int row = table.getSelectedRow();
                    if (row >= 0 && row < attachments.size()) openAttachment(attachments.get(row));
                }
            }
        });

        JButton btnOpen = AppTheme.primaryButton("📂  Open Selected");
        btnOpen.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) { warn("Select an attachment first."); return; }
            openAttachment(attachments.get(row));
        });
        JLabel hint = new JLabel("Images preview here; MP4 opens in the system's default player.");
        hint.setFont(AppTheme.FONT_SMALL);
        hint.setForeground(AppTheme.TEXT_SECONDARY);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        controls.setBackground(AppTheme.BG_CARD);
        controls.add(btnOpen);
        controls.add(hint);

        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        panel.add(controls, BorderLayout.SOUTH);
        return panel;
    }

    private void openAttachment(ComplaintAttachment a) {
        Path path;
        try {
            path = AttachmentService.resolveStoredPath(a.getFilePath());
        } catch (IOException ex) {
            error("Attachment path is invalid:\n" + ex.getMessage());
            return;
        }
        if (!Files.isRegularFile(path)) {
            error("Attachment file is missing:\n" + a.getFileName() + "\n\n" + path);
            return;
        }
        if (!Files.isReadable(path)) {
            error("Attachment file is not readable:\n" + a.getFileName());
            return;
        }

        String ext = AttachmentService.extensionOfName(a.getFileName());
        if (AttachmentService.isImageExtension(ext)) {
            showImagePreview(a, path);
        } else if (AttachmentService.isVideoExtension(ext)) {
            openWithDesktop(a, path);
        } else {
            warn("This attachment type cannot be opened: " + a.getFileName());
        }
    }

    private void showImagePreview(ComplaintAttachment a, Path path) {
        try {
            BufferedImage img = ImageIO.read(path.toFile());
            if (img == null) {
                error("Could not read the image file:\n" + a.getFileName());
                return;
            }
            int maxW = 900, maxH = 650;
            int w = img.getWidth(), h = img.getHeight();
            double scale = Math.min(1.0, Math.min((double) maxW / w, (double) maxH / h));
            int shownW = Math.max(1, (int) (w * scale));
            int shownH = Math.max(1, (int) (h * scale));
            Image shown = scale < 1.0
                ? img.getScaledInstance(shownW, shownH, Image.SCALE_SMOOTH)
                : img;

            JLabel pic = new JLabel(new ImageIcon(shown));
            JScrollPane sp = new JScrollPane(pic);
            sp.setPreferredSize(new Dimension(shownW + 24, shownH + 24));

            JDialog dlg = new JDialog(SwingUtilities.getWindowAncestor(this),
                "Attachment – " + a.getFileName(), Dialog.ModalityType.APPLICATION_MODAL);
            dlg.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
            dlg.setContentPane(sp);
            dlg.pack();
            dlg.setLocationRelativeTo(this);
            dlg.setVisible(true);
        } catch (IOException ex) {
            error("Could not open the image:\n" + ex.getMessage());
        }
    }

    private void openWithDesktop(ComplaintAttachment a, Path path) {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            warn("Opening videos with the system player is not supported on this computer.");
            return;
        }
        try {
            Desktop.getDesktop().open(path.toFile());
        } catch (IOException | UnsupportedOperationException | IllegalArgumentException ex) {
            error("Could not open the video with the default player:\n"
                + a.getFileName() + "\n" + ex.getMessage());
        }
    }

    private void addDetail(JPanel p, String key, String val) {
        JLabel k = new JLabel(key + ":"); k.setFont(AppTheme.FONT_SUBTITLE);
        JLabel v = new JLabel(val);       v.setFont(AppTheme.FONT_BODY);
        p.add(k); p.add(v);
    }

    private void updateStatus(String newStatus) {
        Complaint c = getSelected();
        if (c == null) return;

        String remarks = JOptionPane.showInputDialog(this,
            "Enter admin remarks (optional):", "Remarks for " + c.getTrackingId(),
            JOptionPane.PLAIN_MESSAGE);
        if (remarks == null) return; // cancelled

        try {
            dao.updateStatus(admin, c.getId(), newStatus, remarks);
            JOptionPane.showMessageDialog(this,
                "Complaint " + c.getTrackingId() + " marked as: " + newStatus,
                "Updated", JOptionPane.INFORMATION_MESSAGE);
            String sel = (String) cbFilter.getSelectedItem();
            loadComplaints("All".equals(sel) ? null : sel);
        } catch (Exception ex) {
            error("Update failed: " + ex.getMessage());
        }
    }

    private void warn (String msg) { JOptionPane.showMessageDialog(this, msg, "Warning", JOptionPane.WARNING_MESSAGE); }
    private void error(String msg) { JOptionPane.showMessageDialog(this, msg, "Error",   JOptionPane.ERROR_MESSAGE); }
}
