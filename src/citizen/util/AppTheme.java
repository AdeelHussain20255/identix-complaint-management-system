package citizen.util;

import java.awt.*;

/**
 * Centralised color palette and font constants for the application.
 */
public class AppTheme {

    // Primary palette – deep government-navy
    public static final Color PRIMARY        = new Color(0x1A3A5C);
    public static final Color PRIMARY_LIGHT  = new Color(0x2B5A8A);
    public static final Color ACCENT         = new Color(0x0E9F6E);
    public static final Color ACCENT_LIGHT   = new Color(0x16C47F);
    public static final Color DANGER         = new Color(0xE53E3E);
    public static final Color WARNING        = new Color(0xD97706);

    // Backgrounds
    public static final Color BG_MAIN        = new Color(0xF0F4F8);
    public static final Color BG_CARD        = Color.WHITE;
    public static final Color BG_HEADER      = new Color(0x1A3A5C);
    public static final Color BG_TABLE_ODD   = new Color(0xF7FAFC);
    public static final Color BG_TABLE_EVEN  = Color.WHITE;

    // Text
    public static final Color TEXT_PRIMARY   = new Color(0x1A202C);
    public static final Color TEXT_SECONDARY = new Color(0x4A5568);
    public static final Color TEXT_WHITE     = Color.WHITE;

    // Borders
    public static final Color BORDER         = new Color(0xCBD5E0);

    // Fonts
// Fonts
    public static final Font FONT_TITLE      = new Font("Segoe UI Emoji", Font.BOLD,   24);
    public static final Font FONT_SUBTITLE   = new Font("Segoe UI Emoji", Font.BOLD,   14);
    public static final Font FONT_BODY       = new Font("Segoe UI Emoji", Font.PLAIN,  13);
    public static final Font FONT_SMALL      = new Font("Segoe UI Emoji", Font.PLAIN,  11);
    public static final Font FONT_BUTTON     = new Font("Segoe UI Emoji", Font.BOLD,   12);
    public static final Font FONT_TABLE_HDR  = new Font("Segoe UI Emoji", Font.BOLD,   12);
    public static final Font FONT_TABLE_CELL = new Font("Segoe UI Emoji", Font.PLAIN,  12);

    /** Applies flat look to all common Swing defaults. */
    public static void applyGlobalDefaults() {
        javax.swing.UIManager.put("Panel.background",         BG_MAIN);
        javax.swing.UIManager.put("Table.font",               FONT_TABLE_CELL);
        javax.swing.UIManager.put("TableHeader.font",         FONT_TABLE_HDR);
        javax.swing.UIManager.put("TableHeader.background",   new java.awt.Color(0xDDE6EF));
        javax.swing.UIManager.put("TableHeader.foreground",   TEXT_PRIMARY);
        javax.swing.UIManager.put("TextField.font",           FONT_BODY);
        javax.swing.UIManager.put("ComboBox.font",            FONT_BODY);
        javax.swing.UIManager.put("Label.font",               FONT_BODY);
        javax.swing.UIManager.put("Button.font",              FONT_BUTTON);
        javax.swing.UIManager.put("TabbedPane.font",          FONT_SUBTITLE);
    }

    /** Convenience: create a styled primary button. */
    public static javax.swing.JButton primaryButton(String text) {
        javax.swing.JButton btn = new javax.swing.JButton(text);
        btn.setBackground(PRIMARY);
        btn.setForeground(TEXT_WHITE);
        btn.setFont(FONT_BUTTON);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setOpaque(true);
        return btn;
    }

    /** Convenience: create a styled accent button. */
    public static javax.swing.JButton accentButton(String text) {
        javax.swing.JButton btn = primaryButton(text);
        btn.setBackground(ACCENT);
        return btn;
    }

    /** Convenience: create a styled danger button. */
    public static javax.swing.JButton dangerButton(String text) {
        javax.swing.JButton btn = primaryButton(text);
        btn.setBackground(DANGER);
        return btn;
    }
}
