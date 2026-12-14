package com.mayanhvietnam.desktop;

import com.formdev.flatlaf.FlatClientProperties;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;

/** Khung chung của một màn hình chức năng: tiêu đề, mô tả, nút thao tác và vùng nội dung. */
abstract class FeaturePanel extends JPanel {
    protected final AppContext ctx;
    private final JPanel headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    private boolean loadedOnce;

    FeaturePanel(AppContext ctx, String title, String description) {
        super(new BorderLayout(0, 18));
        this.ctx = ctx;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(26, 30, 12, 30));
        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        JLabel titleLabel = new JLabel(title);
        titleLabel.setForeground(Ui.INK);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 24f));
        JLabel descriptionLabel = new JLabel(description);
        descriptionLabel.setForeground(Ui.MUTED);
        descriptionLabel.setFont(descriptionLabel.getFont().deriveFont(13f));
        JPanel titleStack = new JPanel(new java.awt.GridLayout(2, 1, 0, 6));
        titleStack.setOpaque(false);
        titleStack.add(titleLabel);
        titleStack.add(descriptionLabel);
        headerActions.setOpaque(false);
        heading.add(titleStack, BorderLayout.WEST);
        heading.add(headerActions, BorderLayout.EAST);
        add(heading, BorderLayout.NORTH);
    }

    protected void addHeaderAction(JComponent component) {
        headerActions.add(component);
    }

    /** Tải lại dữ liệu từ database. */
    abstract void reload();

    /** Được gọi khi người dùng chuyển sang màn hình này; chỉ tải dữ liệu lần đầu. */
    void onShown() {
        if (!loadedOnce) {
            loadedOnce = true;
            reload();
        }
    }

    /** Dữ liệu ở màn khác thay đổi: lần mở tới sẽ tải lại. */
    void markStale() {
        loadedOnce = false;
    }

    protected static JButton button(String text) {
        JButton button = new JButton(text);
        button.setFocusPainted(false);
        return button;
    }

    protected static JTextField searchField(String placeholder) {
        JTextField field = new JTextField(24);
        field.setToolTipText(placeholder);
        field.setPreferredSize(new java.awt.Dimension(280, 36));
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        Ui.styleField(field);
        return field;
    }

    /** Lọc bảng theo ô tìm kiếm (không phân biệt hoa thường). */
    protected static <M extends TableModel> void bindSearch(JTextField field, TableRowSorter<M> sorter, Runnable afterFilter) {
        onTextChange(field, () -> {
            String query = field.getText().trim();
            sorter.setRowFilter(query.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(query)));
            if (afterFilter != null) afterFilter.run();
        });
    }

    protected static void onTextChange(JTextField field, Runnable action) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent event) { action.run(); }
            public void removeUpdate(DocumentEvent event) { action.run(); }
            public void changedUpdate(DocumentEvent event) { action.run(); }
        });
    }

    protected static void onDoubleClick(JTable table, Runnable action) {
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent event) {
                if (event.getClickCount() == 2 && table.getSelectedRow() >= 0) action.run();
            }
        });
    }

    protected boolean confirm(String message) {
        return javax.swing.JOptionPane.showConfirmDialog(this, message, "Xác nhận",
                javax.swing.JOptionPane.YES_NO_OPTION, javax.swing.JOptionPane.WARNING_MESSAGE) == javax.swing.JOptionPane.YES_OPTION;
    }
}
