package citizen.ui;

import citizen.dao.NotificationDAO;
import citizen.model.Citizen;
import citizen.model.Notification;
import citizen.util.AppTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Citizen notification inbox.
 *
 * All reads and mark-as-read operations are scoped to the logged-in citizen.
 * Opening this tab does NOT mark anything as read; the citizen uses the
 * "Mark Read" / "Mark All Read" buttons.
 */
public class NotificationPanel extends JPanel {

    private final int             citizenId;
    private final NotificationDAO dao = new NotificationDAO();
    private final Runnable        onUnreadChanged;

    private JTable                    table;
    private DefaultTableModel         model;
    private List<Notification>        notifications = new ArrayList<>();
    private JLabel                    lblUnread;

    private static final String[] COLS = {"Type", "Title", "Message", "Received", "Status"};

    public NotificationPanel(Citizen citizen, Runnable onUnreadChanged) {
        this.citizenId      = citizen.getId();
        this.onUnreadChanged = (onUnreadChanged != null) ? onUnreadChanged : () -> { };
        setLayout(new BorderLayout(0, 0));
        setBackground(AppTheme.BG_MAIN);
        buildUI();
        refresh();
    }

    private void buildUI() {
        add(buildToolbar(), BorderLayout.NORTH);
        add(buildTable(),   BorderLayout.CENTER);
    }

    private JPanel buildToolbar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(AppTheme.BG_CARD);
        bar.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, AppTheme.BORDER),
            new EmptyBorder(10, 16, 10, 16)));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setBackground(AppTheme.BG_CARD);
        lblUnread = new JLabel("Unread: 0");
        lblUnread.setFont(AppTheme.FONT_SMALL);
        lblUnread.setForeground(AppTheme.TEXT_SECONDARY);
        left.add(lblUnread);
        bar.add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setBackground(AppTheme.BG_CARD);
        JButton btnRefresh  = AppTheme.primaryButton("Refresh");
        JButton btnRead     = AppTheme.primaryButton("Mark Read");
        JButton btnAllRead  = AppTheme.accentButton("Mark All Read");
        btnRefresh.addActionListener(e -> refresh());
        btnRead.addActionListener   (e -> markSelectedRead());
        btnAllRead.addActionListener(e -> markAllRead());
        right.add(btnRefresh);
        right.add(btnRead);
        right.add(btnAllRead);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JScrollPane buildTable() {
        model = new DefaultTableModel(COLS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(model);
        table.setRowHeight(28);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFont(AppTheme.FONT_TABLE_CELL);
        table.getTableHeader().setFont(AppTheme.FONT_TABLE_HDR);
        table.getTableHeader().setBackground(new java.awt.Color(0xDDE6EF));
        table.getTableHeader().setForeground(AppTheme.TEXT_PRIMARY);

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object val,
                    boolean sel, boolean focus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, sel, focus, row, col);
                lbl.setOpaque(true);
                Notification n = row < notifications.size() ? notifications.get(row) : null;
                boolean unread = n != null && !n.isRead();

                if (sel) {
                    lbl.setBackground(AppTheme.PRIMARY_LIGHT);
                    lbl.setForeground(Color.WHITE);
                    lbl.setFont(AppTheme.FONT_TABLE_CELL);
                } else {
                    lbl.setBackground(unread ? new Color(0xEAF4FF)
                                             : (row % 2 == 0 ? AppTheme.BG_TABLE_EVEN : AppTheme.BG_TABLE_ODD));
                    lbl.setForeground(AppTheme.TEXT_PRIMARY);
                    lbl.setFont(unread ? AppTheme.FONT_TABLE_CELL.deriveFont(Font.BOLD)
                                       : AppTheme.FONT_TABLE_CELL);
                }

                if (col == 4 && n != null) {
                    lbl.setText(n.isRead() ? "Read" : "Unread");
                    if (!sel) lbl.setForeground(n.isRead() ? AppTheme.ACCENT : AppTheme.DANGER);
                }
                return lbl;
            }
        });

        int[] widths = {125, 190, 360, 140, 80};
        for (int i = 0; i < widths.length; i++)
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) showDetail();
            }
        });

        return new JScrollPane(table);
    }

    // ── Data ──────────────────────────────────────────────────────────────────
    /** Reloads the complete list for the logged-in citizen. */
    public void refresh() {
        try {
            model.setRowCount(0);
            notifications = dao.getByCitizen(citizenId);
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
            int unread = 0;
            for (Notification n : notifications) {
                if (!n.isRead()) unread++;
                model.addRow(new Object[]{
                    prettyType(n.getType()),
                    n.getTitle(),
                    n.getMessage(),
                    n.getCreatedAt() != null ? n.getCreatedAt().format(fmt) : "",
                    n.isRead() ? "Read" : "Unread"
                });
            }
            lblUnread.setText("Unread: " + unread);
            onUnreadChanged.run();
        } catch (Exception ex) {
            error("Could not load notifications: " + ex.getMessage());
        }
    }

    private void markSelectedRead() {
        int row = table.getSelectedRow();
        if (row < 0) { warn("Select a notification first."); return; }
        Notification n = notifications.get(row);
        if (n.isRead()) { refresh(); return; }
        try {
            if (!dao.markRead(n.getNotificationId(), citizenId))
                warn("That notification could not be updated.");
            refresh();
        } catch (Exception ex) {
            error("Could not mark as read: " + ex.getMessage());
        }
    }

    private void markAllRead() {
        try {
            dao.markAllRead(citizenId);
            refresh();
        } catch (Exception ex) {
            error("Could not mark all as read: " + ex.getMessage());
        }
    }

    private void showDetail() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        Notification n = notifications.get(row);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
        String body = n.getTitle() + "\n\n" + n.getMessage()
                    + "\n\nReceived: " + (n.getCreatedAt() != null ? n.getCreatedAt().format(fmt) : "")
                    + "\nType: " + prettyType(n.getType())
                    + "\nStatus: " + (n.isRead() ? "Read" : "Unread");
        JOptionPane.showMessageDialog(this, body, "Notification",
            JOptionPane.INFORMATION_MESSAGE);
    }

    private String prettyType(String type) {
        if (Notification.REGISTRATION.equals(type))        return "Registration";
        if (Notification.COMPLAINT_SUBMITTED.equals(type)) return "Complaint submitted";
        if (Notification.STATUS_CHANGED.equals(type))      return "Status changed";
        if (Notification.RESOLVED.equals(type))            return "Resolved";
        if (Notification.REJECTED.equals(type))            return "Rejected";
        return type != null ? type : "";
    }

    private void warn (String msg) { JOptionPane.showMessageDialog(this, msg, "Warning", JOptionPane.WARNING_MESSAGE); }
    private void error(String msg) { JOptionPane.showMessageDialog(this, msg, "Error",   JOptionPane.ERROR_MESSAGE); }
}
