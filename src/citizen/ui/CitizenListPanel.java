package citizen.ui;

import citizen.dao.CitizenDAO;
import citizen.model.Citizen;
import citizen.util.AppTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;

/**
 * Main panel: search bar, data table, action buttons.
 */
public class CitizenListPanel extends JPanel {

    private final CitizenDAO dao;
    private final Runnable refreshStats;

    private JTable table;
    private DefaultTableModel tableModel;
    private JTextField tfSearch;
    private JLabel lblStatus;

    private static final String[] COLUMNS = {
        "ID", "CNIC", "Full Name", "Age", "Gender", "City", "Province", "Phone", "Status"
    };

    public CitizenListPanel(CitizenDAO dao, Runnable refreshStats) {
        this.dao = dao;
        this.refreshStats = refreshStats;
        setLayout(new BorderLayout(0, 0));
        setBackground(AppTheme.BG_MAIN);
        buildUI();
        loadData(null);
    }

    // ─── UI construction ─────────────────────────────────────────────────────

    private void buildUI() {
        // Top toolbar
        add(buildToolbar(), BorderLayout.NORTH);
        // Table
        add(buildTable(), BorderLayout.CENTER);
        // Status bar
        add(buildStatusBar(), BorderLayout.SOUTH);
    }

    private JPanel buildToolbar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(AppTheme.BG_CARD);
        bar.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0,0,1,0, AppTheme.BORDER),
            new EmptyBorder(10, 16, 10, 16)
        ));

        // Search
        JPanel searchPanel = new JPanel(new BorderLayout(8, 0));
        searchPanel.setBackground(AppTheme.BG_CARD);
        JLabel searchIcon = new JLabel("🔍  Search:");
        searchIcon.setFont(AppTheme.FONT_BODY);
        tfSearch = new JTextField();
        tfSearch.setFont(AppTheme.FONT_BODY);
        tfSearch.setPreferredSize(new Dimension(300, 32));
        tfSearch.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e)  { onSearch(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e)  { onSearch(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { onSearch(); }
        });
        searchPanel.add(searchIcon, BorderLayout.WEST);
        searchPanel.add(tfSearch,   BorderLayout.CENTER);

        // Action buttons
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnPanel.setBackground(AppTheme.BG_CARD);

        JButton btnAdd    = AppTheme.accentButton("➕  Add Citizen");
        JButton btnEdit   = AppTheme.primaryButton("✏  Edit");
        JButton btnDelete = AppTheme.dangerButton("🚫  Deactivate");
        JButton btnRefresh= AppTheme.primaryButton("↻  Refresh");

        btnAdd.addActionListener(e    -> addCitizen());
        btnEdit.addActionListener(e   -> editCitizen());
        btnDelete.addActionListener(e -> deleteCitizen());
        btnRefresh.addActionListener(e-> { tfSearch.setText(""); loadData(null); });

        btnPanel.add(btnAdd);
        btnPanel.add(btnEdit);
        btnPanel.add(btnDelete);
        btnPanel.add(btnRefresh);

        bar.add(searchPanel, BorderLayout.CENTER);
        bar.add(btnPanel,    BorderLayout.EAST);
        return bar;
    }

    private JScrollPane buildTable() {
        tableModel = new DefaultTableModel(COLUMNS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        table.setFont(AppTheme.FONT_TABLE_CELL);
        table.setRowHeight(28);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setGridColor(AppTheme.BORDER);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 1));

        // Header styling
        JTableHeader header = table.getTableHeader();
        header.setBackground(new java.awt.Color(0xDDE6EF));
        header.setForeground(AppTheme.TEXT_PRIMARY);
        header.setFont(AppTheme.FONT_TABLE_HDR);
        header.setReorderingAllowed(false);

        // Column widths
        int[] widths = {40, 130, 150, 45, 65, 100, 100, 120, 70};
        for (int i = 0; i < widths.length; i++)
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

        // Alternating row colours
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val,
                    boolean sel, boolean focus, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, val, sel, focus, row, col);
                if (!sel) {
                    c.setBackground(row % 2 == 0 ? AppTheme.BG_TABLE_EVEN : AppTheme.BG_TABLE_ODD);
                    c.setForeground(AppTheme.TEXT_PRIMARY);
                }
                // Status column
                if (col == 8 && val != null) {
                    boolean alive = val.toString().equals("Active");
                    c.setForeground(alive ? AppTheme.ACCENT : AppTheme.DANGER);
                    ((JLabel)c).setFont(AppTheme.FONT_TABLE_CELL.deriveFont(Font.BOLD));
                }
                return c;
            }
        });

        // Double-click to edit
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) editCitizen();
            }
        });

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(null);
        return scroll;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 6));
        bar.setBackground(new Color(0xEDF2F7));
        bar.setBorder(BorderFactory.createMatteBorder(1,0,0,0, AppTheme.BORDER));
        lblStatus = new JLabel("Ready");
        lblStatus.setFont(AppTheme.FONT_SMALL);
        lblStatus.setForeground(AppTheme.TEXT_SECONDARY);
        bar.add(lblStatus);
        return bar;
    }

    // ─── Data operations ─────────────────────────────────────────────────────

    public void loadData(String keyword) {
        try {
            List<Citizen> list = (keyword == null || keyword.isBlank())
                ? dao.getAllCitizens()
                : dao.searchCitizens(keyword);
            tableModel.setRowCount(0);
            for (Citizen c : list) {
                tableModel.addRow(new Object[]{
                    c.getId(),
                    c.getCnic(),
                    c.getFullName(),
                    c.getAge(),
                    c.getGender(),
                    c.getCity(),
                    c.getProvince(),
                    c.getPhone(),
                    c.isActive() ? "Active" : "Inactive"
                });
            }
            lblStatus.setText("Showing " + list.size() + " citizen(s)" +
                (keyword != null && !keyword.isBlank() ? " matching [" + keyword + "]" : ""));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error loading data: " + ex.getMessage(),
                "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onSearch() {
        loadData(tfSearch.getText().trim());
    }

    private void addCitizen() {
        CitizenFormDialog dlg = new CitizenFormDialog(
            (Frame) SwingUtilities.getWindowAncestor(this), null);
        dlg.setVisible(true);
        if (dlg.isSaved()) {
            try {
                boolean ok = dao.addCitizen(dlg.getCitizen());
                if (ok) {
                    loadData(null);
                    refreshStats.run();
                    JOptionPane.showMessageDialog(this, "Citizen added successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void editCitizen() {
        int row = table.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Please select a citizen to edit.", "No Selection", JOptionPane.WARNING_MESSAGE); return; }
        int id = (int) tableModel.getValueAt(row, 0);
        try {
            Citizen c = dao.getCitizenById(id);
            if (c == null) return;
            CitizenFormDialog dlg = new CitizenFormDialog(
                (Frame) SwingUtilities.getWindowAncestor(this), c);
            dlg.setVisible(true);
            if (dlg.isSaved()) {
                boolean ok = dao.updateCitizen(dlg.getCitizen());
                if (ok) { loadData(tfSearch.getText().trim()); refreshStats.run(); }
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteCitizen() {
        int row = table.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Please select a citizen to deactivate.", "No Selection", JOptionPane.WARNING_MESSAGE); return; }
        int id   = (int) tableModel.getValueAt(row, 0);
        String name = (String) tableModel.getValueAt(row, 2);
        int confirm = JOptionPane.showConfirmDialog(this,
            "Deactivate citizen [" + name + "]?\nThe account can no longer log in, but all complaint\nrecords are kept (they are government records).\nYou can re-activate it later via Edit.",
            "Confirm Deactivate", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm == JOptionPane.YES_OPTION) {
            try {
                dao.deactivateCitizen(id);
                loadData(tfSearch.getText().trim());
                refreshStats.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
