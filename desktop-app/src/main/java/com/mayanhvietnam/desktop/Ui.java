package com.mayanhvietnam.desktop;

import com.formdev.flatlaf.FlatClientProperties;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.Normalizer;
import java.text.NumberFormat;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

/** Tiện ích giao diện hiện đại: bảng màu, thẻ bo góc, nhãn viên thuốc (pill), nút phẳng, bảng và xuất CSV. */
final class Ui {
    static final Color INK = new Color(22, 31, 44);
    static final Color MUTED = new Color(102, 114, 130);
    static final Color ORANGE = new Color(232, 86, 42);
    static final Color ORANGE_HOVER = new Color(212, 72, 30);
    static final Color GREEN = new Color(22, 148, 86);
    static final Color RED = new Color(214, 54, 56);
    static final Color BLUE = new Color(37, 99, 235);
    static final Color PURPLE = new Color(124, 58, 237);
    static final Color PAGE = new Color(244, 246, 250);
    static final Color BORDER = new Color(226, 232, 240);
    static final Border CELL_PADDING = BorderFactory.createEmptyBorder(0, 12, 0, 12);

    private static final NumberFormat MONEY = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private Ui() {}

    static String money(long value) { return MONEY.format(value) + " ₫"; }

    static OffsetDateTime parseTime(String iso) {
        if (iso == null || iso.isBlank()) return null;
        try {
            return OffsetDateTime.parse(iso).atZoneSameInstant(VIETNAM).toOffsetDateTime();
        } catch (RuntimeException error) {
            return null;
        }
    }

    static String dateTime(String iso) {
        OffsetDateTime time = parseTime(iso);
        return time == null ? "" : DATE_TIME.format(time);
    }

    /** Mốc thời gian: hiển thị dd/MM/yyyy HH:mm nhưng sắp xếp theo thứ tự thời gian thực. */
    record DateTime(String iso, long epochSeconds) implements Comparable<DateTime> {
        static DateTime of(String iso) {
            OffsetDateTime time = parseTime(iso);
            return new DateTime(iso, time == null ? Long.MIN_VALUE : time.toEpochSecond());
        }
        @Override public int compareTo(DateTime other) { return Long.compare(epochSeconds, other.epochSeconds); }
        @Override public String toString() { return dateTime(iso); }
    }

    static String slugify(String text) {
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D');
        return normalized.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    /** Giữ nguyên viền bo góc mượt của FlatLaf và chỉ gắn thuộc tính hiện đại. */
    static void styleField(JTextField field) {
        field.putClientProperty(FlatClientProperties.STYLE, "arc: 10; background: #FFFFFF;");
    }

    static void placeholder(JTextField field, String hint) {
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, hint);
    }

    static JButton primary(String text) {
        JButton button = flatButton(text, ORANGE, Color.WHITE, ORANGE_HOVER, 10);
        button.setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
        button.setFont(button.getFont().deriveFont(Font.BOLD, 13f));
        return button;
    }

    /** Nút tự vẽ nền bo góc mượt, không bị ghi đè màu bởi Look & Feel hệ thống. */
    static JButton flatButton(String text, Color background, Color foreground, Color hoverBackground, int arc) {
        return new FlatButton(text, background, foreground, hoverBackground, arc);
    }

    /** Thẻ nội dung màu trắng bo góc 14px có viền mảnh hiện đại. */
    static JPanel card() {
        return roundedCard(14, 16, 18);
    }

    static RoundedPanel roundedCard(int arc, int padV, int padH) {
        RoundedPanel panel = new RoundedPanel(arc, Color.WHITE, BORDER);
        panel.setLayout(new BorderLayout(0, 12));
        panel.setBorder(BorderFactory.createEmptyBorder(padV, padH, padV, padH));
        return panel;
    }

    /** Nhãn viên thuốc bo tròn 100% dùng cho vai trò, trạng thái, khuyến mãi. */
    static PillLabel pill(String text, Color bg, Color fg) {
        return new PillLabel(text, bg, fg);
    }

    /** Biểu tượng tròn chứa 2 chữ cái đầu tên người dùng. */
    static JComponent avatar(String name, Color bg) {
        String initials = initialsOf(name);
        return new JComponent() {
            {
                Dimension d = new Dimension(32, 32);
                setPreferredSize(d);
                setMinimumSize(d);
                setMaximumSize(d);
                setOpaque(false);
            }
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setColor(bg);
                g.fillOval(0, 0, getWidth(), getHeight());
                g.setColor(Color.WHITE);
                g.setFont(new Font("Segoe UI", Font.BOLD, 12));
                FontMetrics fm = g.getFontMetrics();
                int x = (getWidth() - fm.stringWidth(initials)) / 2;
                int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g.drawString(initials, x, y);
                g.dispose();
            }
        };
    }

    private static String initialsOf(String name) {
        if (name == null || name.isBlank()) return "U";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }

    static JLabel sectionTitle(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(INK);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 15f));
        return label;
    }

    static void styleTable(JTable table) {
        table.setRowHeight(40);
        table.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(new Color(238, 241, 246));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setAutoCreateRowSorter(false);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setBackground(new Color(248, 250, 252));
        table.getTableHeader().setForeground(MUTED);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD, 12f));
        DefaultTableCellRenderer left = paddedRenderer(SwingConstants.LEFT);
        DefaultTableCellRenderer right = paddedRenderer(SwingConstants.RIGHT);
        table.setDefaultRenderer(Object.class, left);
        table.setDefaultRenderer(String.class, left);
        table.setDefaultRenderer(DateTime.class, left);
        table.setDefaultRenderer(Money.class, right);
        table.setDefaultRenderer(Integer.class, right);
        table.setDefaultRenderer(Long.class, right);
    }

    private static DefaultTableCellRenderer paddedRenderer(int alignment) {
        return new DefaultTableCellRenderer() {
            { setHorizontalAlignment(alignment); }
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
                super.getTableCellRendererComponent(table, value, selected, focus, row, column);
                setBorder(CELL_PADDING);
                return this;
            }
        };
    }

    /** Renderer hiển thị ảnh thu nhỏ của sản phẩm trong cột bảng (tải nền và tự repaint). */
    static DefaultTableCellRenderer thumbRenderer(int size) {
        return new DefaultTableCellRenderer() {
            { setHorizontalAlignment(SwingConstants.CENTER); }
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
                super.getTableCellRendererComponent(table, "", selected, focus, row, column);
                String url = value == null ? "" : String.valueOf(value);
                setIcon(ImageStore.tableThumb(url, size, table::repaint));
                setText("");
                setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
                return this;
            }
        };
    }

    static void setWidths(JTable table, int... widths) {
        for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    static JComponent wrapTitle(String title, JComponent body) {
        JPanel panel = card();
        panel.add(sectionTitle(title), BorderLayout.NORTH);
        panel.add(body, BorderLayout.CENTER);
        return panel;
    }

    /** Xuất các dòng đang hiển thị của bảng ra file CSV (UTF-8 có BOM để Excel đọc đúng tiếng Việt). */
    static void exportCsv(Component parent, JTable table, String defaultName) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Xuất dữ liệu ra file CSV (mở bằng Excel)");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV (*.csv)", "csv"));
        chooser.setSelectedFile(new File(defaultName + ".csv"));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".csv")) file = new File(file.getParentFile(), file.getName() + ".csv");
        try (BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');
            List<String> header = new ArrayList<>();
            for (int c = 0; c < table.getColumnCount(); c++) header.add(csv(table.getColumnName(c)));
            writer.write(String.join(",", header));
            writer.newLine();
            for (int r = 0; r < table.getRowCount(); r++) {
                List<String> cells = new ArrayList<>();
                for (int c = 0; c < table.getColumnCount(); c++) {
                    Object value = table.getValueAt(r, c);
                    cells.add(csv(value instanceof Money money ? Long.toString(money.value()) : String.valueOf(value == null ? "" : value)));
                }
                writer.write(String.join(",", cells));
                writer.newLine();
            }
            JOptionPane.showMessageDialog(parent, "Đã xuất " + table.getRowCount() + " dòng ra\n" + file.getAbsolutePath(), "Xuất file thành công", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException error) {
            JOptionPane.showMessageDialog(parent, "Không ghi được file: " + error.getMessage(), "Có lỗi", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String csv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    /** Giá trị tiền tệ: hiển thị có định dạng nhưng vẫn sắp xếp đúng theo số. */
    record Money(long value) implements Comparable<Money> {
        @Override public int compareTo(Money other) { return Long.compare(value, other.value); }
        @Override public String toString() { return money(value); }
    }

    /** Cột của bảng: tên, kiểu dữ liệu (để sắp xếp) và cách lấy giá trị từ đối tượng. */
    record Column<T>(String name, Class<?> type, Function<T, Object> getter) {}

    static Color blend(Color a, Color b, double ratio) {
        double keep = 1.0 - ratio;
        return new Color(
                (int) Math.round(a.getRed() * keep + b.getRed() * ratio),
                (int) Math.round(a.getGreen() * keep + b.getGreen() * ratio),
                (int) Math.round(a.getBlue() * keep + b.getBlue() * ratio));
    }

    /** Panel bo góc có viền mượt và có thể đổi màu viền khi di chuột (hover). */
    static class RoundedPanel extends JPanel {
        private final int arc;
        private Color fillColor;
        private Color strokeColor;

        RoundedPanel(int arc, Color fillColor, Color strokeColor) {
            this.arc = arc;
            this.fillColor = fillColor;
            this.strokeColor = strokeColor;
            setOpaque(false);
        }

        void setStrokeColor(Color color) {
            this.strokeColor = color;
            repaint();
        }

        void setFillColor(Color color) {
            this.fillColor = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            // Bóng đổ cực nhẹ phía dưới thẻ tạo chiều sâu hiện đại
            g.setColor(new Color(15, 23, 42, 10));
            g.fillRoundRect(1, 2, w - 2, h - 2, arc, arc);
            g.setColor(fillColor);
            g.fillRoundRect(0, 0, w - 2, h - 3, arc, arc);
            if (strokeColor != null) {
                g.setColor(strokeColor);
                g.drawRoundRect(0, 0, w - 2, h - 3, arc, arc);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    /** Nhãn dạng viên thuốc bo tròn hoàn toàn. */
    static final class PillLabel extends JLabel {
        private Color pillBg;

        PillLabel(String text, Color bg, Color fg) {
            super(text);
            this.pillBg = bg;
            setForeground(fg);
            setOpaque(false);
            setFont(new Font("Segoe UI", Font.BOLD, 11));
            setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        }

        void updateStyle(String text, Color bg, Color fg) {
            setText(text);
            this.pillBg = bg;
            setForeground(fg);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(pillBg);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    static final class FlatButton extends JButton {
        private final Color hoverBackground;
        private final int arc;
        private Color leftIndicator;

        FlatButton(String text, Color background, Color foreground, Color hoverBackground, int arc) {
            super(text);
            this.hoverBackground = hoverBackground;
            this.arc = arc;
            setUI(new BasicButtonUI());
            setBackground(background);
            setForeground(foreground);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void setLeftIndicator(Color color) {
            this.leftIndicator = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color bg = getBackground();
            if (!isEnabled()) {
                bg = blend(bg, Color.WHITE, 0.55);
            } else if (getModel().isPressed()) {
                bg = bg.darker();
            } else if (getModel().isRollover()) {
                bg = hoverBackground != null ? hoverBackground : blend(bg, Color.WHITE, 0.08);
            }
            g.setColor(bg);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            if (leftIndicator != null) {
                g.setColor(leftIndicator);
                g.fillRoundRect(0, 7, 4, Math.max(8, getHeight() - 14), 4, 4);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    /** Bảng dữ liệu tổng quát cho một danh sách đối tượng bất kỳ. */
    static final class ListTableModel<T> extends AbstractTableModel {
        private final List<Column<T>> columns;
        private List<T> rows = List.of();

        ListTableModel(List<Column<T>> columns) { this.columns = columns; }

        void setRows(List<T> rows) { this.rows = rows; fireTableDataChanged(); }
        List<T> rows() { return rows; }
        T get(int row) { return rows.get(row); }
        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return columns.size(); }
        @Override public String getColumnName(int column) { return columns.get(column).name(); }
        @Override public Class<?> getColumnClass(int column) { return columns.get(column).type(); }
        @Override public Object getValueAt(int row, int column) { return columns.get(column).getter().apply(rows.get(row)); }
    }
}
