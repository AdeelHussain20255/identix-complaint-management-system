package citizen.ui;

import citizen.dao.ReportDAO;
import citizen.model.Admin;
import citizen.model.ComplaintReportRow;
import citizen.model.Department;
import citizen.util.AppTheme;
import citizen.util.ComplaintReportPdfGenerator;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

public class AdminReportsPanel extends JPanel {

    private static final DateTimeFormatter FILE_TIMESTAMP =
        DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.ENGLISH);

    private final Admin admin;
    private final ReportDAO reportDAO = new ReportDAO();
    private final JComboBox<Department> departmentCombo = new JComboBox<>();
    private final JButton generateButton = AppTheme.primaryButton("Generate PDF Report");
    private final JLabel statusLabel = new JLabel("Ready.");

    public AdminReportsPanel(Admin admin) {
        super(new BorderLayout(0, 16));
        this.admin = admin;
        setBackground(AppTheme.BG_MAIN);
        setBorder(new EmptyBorder(20, 24, 20, 24));
        add(buildHeader(), BorderLayout.NORTH);
        add(buildContent(), BorderLayout.CENTER);
        loadDepartments();
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setOpaque(false);

        JLabel title = new JLabel("Department Complaint Reports");
        title.setFont(AppTheme.FONT_TITLE);
        title.setForeground(AppTheme.PRIMARY);
        title.setAlignmentX(LEFT_ALIGNMENT);

        JLabel subtitle = new JLabel(
            "Generate a complete PDF report for complaints in a department.");
        subtitle.setFont(AppTheme.FONT_BODY);
        subtitle.setForeground(AppTheme.TEXT_SECONDARY);
        subtitle.setAlignmentX(LEFT_ALIGNMENT);

        header.add(title);
        header.add(Box.createVerticalStrut(4));
        header.add(subtitle);
        return header;
    }

    private JPanel buildContent() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(AppTheme.BG_CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(AppTheme.BORDER),
            new EmptyBorder(24, 24, 24, 24)));

        JLabel departmentLabel = new JLabel("Department:");
        departmentLabel.setFont(AppTheme.FONT_SUBTITLE);
        departmentLabel.setForeground(AppTheme.PRIMARY);

        departmentCombo.setFont(AppTheme.FONT_BODY);
        departmentCombo.setPreferredSize(new Dimension(360, 32));

        generateButton.setPreferredSize(new Dimension(190, 38));
        generateButton.addActionListener(e -> generateReport());

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        form.setOpaque(false);
        form.setAlignmentX(LEFT_ALIGNMENT);
        form.add(departmentLabel);
        form.add(departmentCombo);
        form.add(generateButton);

        statusLabel.setFont(AppTheme.FONT_BODY);
        statusLabel.setForeground(AppTheme.TEXT_SECONDARY);
        statusLabel.setAlignmentX(LEFT_ALIGNMENT);

        JLabel note = new JLabel(
            "The report includes every complaint in the selected department, regardless of status.");
        note.setFont(AppTheme.FONT_SMALL);
        note.setForeground(AppTheme.TEXT_SECONDARY);
        note.setAlignmentX(LEFT_ALIGNMENT);

        card.add(form);
        card.add(Box.createVerticalStrut(18));
        card.add(statusLabel);
        card.add(Box.createVerticalStrut(8));
        card.add(note);

        JPanel content = new JPanel(new BorderLayout());
        content.setOpaque(false);
        content.add(card, BorderLayout.NORTH);
        return content;
    }

    private void loadDepartments() {
        departmentCombo.removeAllItems();
        try {
            List<Department> departments = reportDAO.getAvailableDepartments(admin);
            for (Department department : departments) {
                departmentCombo.addItem(department);
            }
            if (departmentCombo.getItemCount() == 0) {
                generateButton.setEnabled(false);
                departmentCombo.setEnabled(false);
                statusLabel.setText("No departments are available.");
                return;
            }
            departmentCombo.setSelectedIndex(0);
            if (!admin.isSuperAdmin()) {
                departmentCombo.setEnabled(false);
            }
        } catch (SQLException ex) {
            generateButton.setEnabled(false);
            departmentCombo.setEnabled(false);
            statusLabel.setText("Could not load departments.");
            showError("Could not load departments.", ex);
        }
    }

    private void generateReport() {
        Department department = (Department) departmentCombo.getSelectedItem();
        if (department == null) {
            showError("Select a department first.", null);
            return;
        }

        List<ComplaintReportRow> rows;
        try {
            rows = reportDAO.getDepartmentReport(admin, department.getDeptId());
        } catch (SQLException ex) {
            showError("Could not load complaints for this department.", ex);
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save Department Complaint Report");
        chooser.setFileFilter(new FileNameExtensionFilter("PDF files", "pdf"));
        chooser.setSelectedFile(new File(defaultReportName(department)));

        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File selected = chooser.getSelectedFile();
        if (!selected.getName().toLowerCase(Locale.ENGLISH).endsWith(".pdf")) {
            selected = new File(selected.getParentFile(), selected.getName() + ".pdf");
        }

        boolean overwriteConfirmed = false;
        if (selected.exists()) {
            int answer = JOptionPane.showConfirmDialog(
                this,
                "The file already exists:\n" + selected.getAbsolutePath() + "\n\nReplace it?",
                "Confirm Replace",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) {
                return;
            }
            overwriteConfirmed = true;
        }

        final File target = selected;
        final boolean confirmed = overwriteConfirmed;
        final LocalDateTime generatedAt = LocalDateTime.now();

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        generateButton.setEnabled(false);
        departmentCombo.setEnabled(false);
        statusLabel.setText("Generating report...");

        SwingWorker<File, Void> worker = new SwingWorker<File, Void>() {
            @Override
            protected File doInBackground() throws Exception {
                ComplaintReportPdfGenerator.generate(
                    target, department, rows, generatedAt, confirmed);
                return target;
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                generateButton.setEnabled(departmentCombo.getItemCount() > 0);
                departmentCombo.setEnabled(admin.isSuperAdmin()
                    && departmentCombo.getItemCount() > 0);
                try {
                    File saved = get();
                    statusLabel.setText("Saved: " + saved.getAbsolutePath());
                    JOptionPane.showMessageDialog(
                        AdminReportsPanel.this,
                        "Report saved successfully:\n" + saved.getAbsolutePath(),
                        "Report Generated",
                        JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    statusLabel.setText("Report generation was interrupted.");
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    statusLabel.setText("Report generation failed.");
                    showError("Could not generate the PDF report.", cause);
                }
            }
        };
        worker.execute();
    }

    private static String defaultReportName(Department department) {
        String name = department.getName() == null ? "department" : department.getName();
        String safeName = name.replaceAll("[^A-Za-z0-9._-]+", "_");
        if (safeName.isEmpty()) {
            safeName = "department";
        }
        return "IDENTIX_" + safeName + "_Complaints_"
            + LocalDateTime.now().format(FILE_TIMESTAMP) + ".pdf";
    }

    private void showError(String message, Throwable cause) {
        String detail = "";
        if (cause != null) {
            String causeMessage = cause.getMessage() == null
                ? cause.toString()
                : cause.getMessage();
            detail = "\n\n" + causeMessage;
        }
        JOptionPane.showMessageDialog(
            this,
            message + detail,
            "Report Error",
            JOptionPane.ERROR_MESSAGE);
    }
}
