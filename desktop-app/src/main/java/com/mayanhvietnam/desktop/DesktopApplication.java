package com.mayanhvietnam.desktop;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Color;
import java.awt.Font;
import java.awt.Insets;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class DesktopApplication {
    private DesktopApplication() {}

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        SwingUtilities.invokeLater(() -> {
            installModernTheme();
            try {
                DatabaseConfig config = DatabaseConfig.load();
                DatabaseClient client = new DatabaseClient(config);
                client.testConnection();
                new MainFrame(client).setVisible(true);
            } catch (Exception error) {
                javax.swing.JOptionPane.showMessageDialog(
                        null,
                        error.getMessage(),
                        "Không kết nối được cơ sở dữ liệu MySQL",
                        javax.swing.JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    /** Thiết lập giao diện hiện đại FlatLaf: font Segoe UI, bo góc mượt, thanh cuộn mảnh và màu nhấn cam. */
    static void installModernTheme() {
        try {
            UIManager.put("defaultFont", new Font("Segoe UI", Font.PLAIN, 13));
            UIManager.put("Component.arc", 10);
            UIManager.put("Button.arc", 10);
            UIManager.put("TextComponent.arc", 10);
            UIManager.put("CheckBox.arc", 6);
            UIManager.put("ProgressBar.arc", 999);
            UIManager.put("Component.focusWidth", 1);
            UIManager.put("Component.innerFocusWidth", 0);
            UIManager.put("Component.focusColor", new Color(232, 86, 42));
            UIManager.put("Component.borderColor", new Color(214, 221, 230));
            UIManager.put("Component.focusedBorderColor", new Color(232, 86, 42));

            UIManager.put("Button.background", Color.WHITE);
            UIManager.put("Button.hoverBackground", new Color(246, 248, 251));
            UIManager.put("Button.pressedBackground", new Color(236, 240, 245));
            UIManager.put("Button.borderColor", new Color(212, 220, 228));
            UIManager.put("Button.hoverBorderColor", new Color(186, 197, 210));
            UIManager.put("Button.margin", new Insets(7, 14, 7, 14));

            UIManager.put("TextField.margin", new Insets(6, 10, 6, 10));
            UIManager.put("PasswordField.margin", new Insets(6, 10, 6, 10));
            UIManager.put("ComboBox.padding", new Insets(5, 10, 5, 10));

            UIManager.put("TabbedPane.underlineColor", new Color(232, 86, 42));
            UIManager.put("TabbedPane.inactiveUnderlineColor", new Color(232, 86, 42));
            UIManager.put("TabbedPane.hoverColor", new Color(247, 249, 252));
            UIManager.put("TabbedPane.tabHeight", 38);
            UIManager.put("TabbedPane.tabSelectionHeight", 3);
            UIManager.put("TabbedPane.contentSeparatorColor", new Color(228, 233, 240));

            UIManager.put("ScrollBar.width", 10);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
            UIManager.put("ScrollBar.track", new Color(245, 247, 250));
            UIManager.put("ScrollBar.thumb", new Color(204, 212, 222));
            UIManager.put("ScrollBar.hoverThumbColor", new Color(172, 183, 196));
            UIManager.put("ScrollBar.showButtons", false);

            UIManager.put("Table.selectionBackground", new Color(255, 242, 236));
            UIManager.put("Table.selectionForeground", new Color(24, 33, 47));
            UIManager.put("Table.selectionInactiveBackground", new Color(248, 244, 242));
            UIManager.put("Table.selectionInactiveForeground", new Color(24, 33, 47));
            UIManager.put("Table.showHorizontalLines", true);
            UIManager.put("Table.showVerticalLines", false);
            UIManager.put("Table.gridColor", new Color(238, 241, 246));
            UIManager.put("TableHeader.height", 38);
            UIManager.put("TableHeader.background", new Color(248, 250, 252));
            UIManager.put("TableHeader.foreground", new Color(100, 112, 128));
            UIManager.put("TableHeader.bottomSeparatorColor", new Color(226, 232, 240));
            UIManager.put("TableHeader.separatorColor", new Color(240, 243, 247));

            UIManager.put("SplitPane.dividerSize", 8);
            UIManager.put("SplitPaneDivider.gripDotCount", 3);

            FlatLightLaf.setup();
        } catch (Exception ignored) {
            // Giữ giao diện mặc định nếu không khởi tạo được FlatLaf.
        }
    }
}
