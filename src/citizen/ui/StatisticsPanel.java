package citizen.ui;

import citizen.dao.CitizenDAO;
import citizen.util.AppTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/**
 * Dashboard panel showing key statistics.
 */
public class StatisticsPanel extends JPanel {

    private final CitizenDAO dao;

    public StatisticsPanel(CitizenDAO dao) {
        this.dao = dao;
        setBackground(AppTheme.BG_MAIN);
        setLayout(new BorderLayout(0, 16));
        setBorder(new EmptyBorder(20, 20, 20, 20));
        build();
    }

    public void refresh() {
        removeAll();
        build();
        revalidate();
        repaint();
    }

    private void build() {
        // ── Title ─────────────────────────────────────────────────────────────
        JLabel title = new JLabel("📊  Statistics & Dashboard");
        title.setFont(AppTheme.FONT_TITLE);
        title.setForeground(AppTheme.PRIMARY);
        title.setBorder(new EmptyBorder(0, 0, 10, 0));
        add(title, BorderLayout.NORTH);

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBackground(AppTheme.BG_MAIN);

        try {
            int total  = dao.getTotalCount();
            int male   = dao.getCountByGender("Male");
            int female = dao.getCountByGender("Female");

            // ── Summary cards ─────────────────────────────────────────────────
            JPanel cards = new JPanel(new GridLayout(1, 3, 16, 0));
            cards.setBackground(AppTheme.BG_MAIN);
            cards.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
            cards.add(statCard("Total Citizens", String.valueOf(total),  AppTheme.PRIMARY));
            cards.add(statCard("Male",            String.valueOf(male),   new Color(0x2B6CB0)));
            cards.add(statCard("Female",          String.valueOf(female), new Color(0x97266D)));
            content.add(cards);
            content.add(Box.createVerticalStrut(24));

            // ── Gender bar ────────────────────────────────────────────────────
            if (total > 0) {
                content.add(sectionLabel("Gender Distribution"));
                content.add(Box.createVerticalStrut(8));
                content.add(genderBar(male, female, total));
                content.add(Box.createVerticalStrut(24));
            }

            // ── Province breakdown ────────────────────────────────────────────
            content.add(sectionLabel("Citizens by Province"));
            content.add(Box.createVerticalStrut(8));
            String[] provinces = {"Sindh","Punjab","KPK","Balochistan","Federal","Gilgit-Baltistan","AJK"};
            for (String p : provinces) {
                int cnt = dao.getCountByProvince(p);
                if (cnt > 0) content.add(provincRow(p, cnt, total));
            }
            content.add(Box.createVerticalStrut(24));

            // ── Top cities ────────────────────────────────────────────────────
            content.add(sectionLabel("Top Cities"));
            content.add(Box.createVerticalStrut(8));
            List<String[]> cities = dao.getCitiesWithCount();
            int rank = 1;
            for (String[] row : cities) {
                if (rank > 8) break;
                content.add(cityRow(rank++, row[0], Integer.parseInt(row[1])));
            }

            // ── Complaints per department (JOIN + GROUP BY in the database) ───
            content.add(Box.createVerticalStrut(24));
            content.add(sectionLabel("Complaints by Department"));
            content.add(Box.createVerticalStrut(8));
            java.util.Map<String,Integer> perDept = new citizen.dao.LookupDAO().getComplaintsPerDepartment();
            int allComplaints = 0;
            for (int v : perDept.values()) allComplaints += v;
            for (java.util.Map.Entry<String,Integer> e : perDept.entrySet())
                content.add(provincRow(e.getKey(), e.getValue(), Math.max(allComplaints, 1)));

        } catch (Exception ex) {
            content.add(new JLabel("Error loading stats: " + ex.getMessage()));
        }

        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        add(scroll, BorderLayout.CENTER);
    }

    // ─── helpers ──────────────────────────────────────────────────────────────

    private JPanel statCard(String label, String value, Color color) {
        JPanel card = new JPanel(new GridLayout(2, 1, 0, 4));
        card.setBackground(color);
        card.setBorder(new EmptyBorder(20, 24, 20, 24));
        JLabel val = new JLabel(value, SwingConstants.CENTER);
        val.setFont(new Font("Segoe UI", Font.BOLD, 36));
        val.setForeground(Color.WHITE);
        JLabel lbl = new JLabel(label, SwingConstants.CENTER);
        lbl.setFont(AppTheme.FONT_SUBTITLE);
        lbl.setForeground(new Color(255,255,255,200));
        card.add(val);
        card.add(lbl);
        return card;
    }

    private JLabel sectionLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(AppTheme.FONT_SUBTITLE);
        lbl.setForeground(AppTheme.PRIMARY);
        lbl.setAlignmentX(LEFT_ALIGNMENT);
        return lbl;
    }

    private JPanel genderBar(int male, int female, int total) {
        JPanel wrap = new JPanel(new BorderLayout(8, 0));
        wrap.setBackground(AppTheme.BG_MAIN);
        wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        wrap.setAlignmentX(LEFT_ALIGNMENT);

        JPanel bar = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                int w = getWidth();
                int mw = (int)((double) male / total * w);
                g.setColor(new Color(0x2B6CB0));
                g.fillRoundRect(0, 0, mw, getHeight(), 8, 8);
                g.setColor(new Color(0x97266D));
                g.fillRoundRect(mw, 0, w - mw, getHeight(), 8, 8);
                g.setColor(Color.WHITE);
                g.setFont(AppTheme.FONT_SMALL);
                if (mw > 40) g.drawString("Male " + male, 8, 14);
                if (w - mw > 60) g.drawString("Female " + female, mw + 8, 14);
            }
        };
        bar.setPreferredSize(new Dimension(0, 28));
        wrap.add(bar, BorderLayout.CENTER);
        return wrap;
    }

    private JPanel provincRow(String name, int cnt, int total) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setBackground(AppTheme.BG_MAIN);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        row.setAlignmentX(LEFT_ALIGNMENT);

        JLabel lbl = new JLabel(name);
        lbl.setFont(AppTheme.FONT_BODY);
        lbl.setPreferredSize(new Dimension(150, 20));

        JPanel barWrap = new JPanel(new BorderLayout());
        barWrap.setBackground(new Color(0xE2E8F0));

        int pct = (int)((double) cnt / total * 100);
        JPanel fill = new JPanel();
        fill.setBackground(AppTheme.ACCENT);
        fill.setPreferredSize(new Dimension(pct * 3, 18));
        barWrap.add(fill, BorderLayout.WEST);

        JLabel count = new JLabel(" " + cnt);
        count.setFont(AppTheme.FONT_SMALL);
        count.setForeground(AppTheme.TEXT_SECONDARY);

        row.add(lbl,     BorderLayout.WEST);
        row.add(barWrap, BorderLayout.CENTER);
        row.add(count,   BorderLayout.EAST);
        return row;
    }

    private JPanel cityRow(int rank, String city, int cnt) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 3));
        row.setBackground(rank % 2 == 0 ? AppTheme.BG_TABLE_EVEN : AppTheme.BG_TABLE_ODD);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        row.setAlignmentX(LEFT_ALIGNMENT);

        JLabel rankLbl = new JLabel("#" + rank);
        rankLbl.setFont(AppTheme.FONT_BODY);
        rankLbl.setForeground(AppTheme.TEXT_SECONDARY);
        rankLbl.setPreferredSize(new Dimension(30, 20));

        JLabel cityLbl = new JLabel(city);
        cityLbl.setFont(AppTheme.FONT_BODY);
        cityLbl.setPreferredSize(new Dimension(160, 20));

        JLabel cntLbl = new JLabel(cnt + " citizens");
        cntLbl.setFont(AppTheme.FONT_SMALL);
        cntLbl.setForeground(AppTheme.ACCENT);

        row.add(rankLbl);
        row.add(cityLbl);
        row.add(cntLbl);
        return row;
    }
}
