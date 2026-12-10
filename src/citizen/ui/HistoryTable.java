package citizen.ui;

import citizen.model.StatusHistory;
import citizen.util.AppTheme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.Dimension;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Small read-only table showing a complaint's audit trail (complaint_status_history). */
final class HistoryTable {
    private HistoryTable() {}

    static JComponent build(List<StatusHistory> history) {
        String[] cols = {"When", "From", "To", "Changed by", "Remarks"};
        DefaultTableModel m = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
        for (StatusHistory h : history) {
            m.addRow(new Object[]{
                h.getChangedAt() != null ? h.getChangedAt().format(fmt) : "",
                h.getOldStatus() != null ? h.getOldStatus() : "—",
                h.getNewStatus(),
                h.getChangedBy() != null ? h.getChangedBy() : "Citizen / System",
                h.getRemarks()   != null ? h.getRemarks()   : ""
            });
        }
        JTable t = new JTable(m);
        t.setRowHeight(24);
        t.setFont(AppTheme.FONT_TABLE_CELL);
        t.getTableHeader().setFont(AppTheme.FONT_TABLE_HDR);
        t.getColumnModel().getColumn(0).setPreferredWidth(120);
        t.getColumnModel().getColumn(4).setPreferredWidth(200);
        JScrollPane sp = new JScrollPane(t);
        sp.setPreferredSize(new Dimension(620, 130));
        return sp;
    }
}
