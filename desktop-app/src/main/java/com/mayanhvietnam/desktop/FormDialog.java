package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * Hộp thoại nhập liệu dùng chung cho các màn hình thêm/sửa (danh mục, thương hiệu, chi nhánh, khách hàng).
 * Mỗi ô nhập được đặt tên bằng một khóa để đọc lại giá trị sau khi người dùng bấm Lưu.
 */
final class FormDialog extends JDialog {
    private final JPanel fields = new JPanel(new GridBagLayout());
    private final Map<String, Component> inputs = new LinkedHashMap<>();
    private Function<FormDialog, String> validator = form -> null;
    private boolean saved;
    private int row;

    FormDialog(Component owner, String title) {
        super(SwingUtilities.getWindowAncestor(owner), title, ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel content = new JPanel(new BorderLayout(0, 18));
        content.setBorder(BorderFactory.createEmptyBorder(22, 26, 20, 26));
        JLabel heading = new JLabel(title);
        heading.setFont(heading.getFont().deriveFont(19f));
        content.add(heading, BorderLayout.NORTH);
        content.add(fields, BorderLayout.CENTER);
        JButton cancel = new JButton("Hủy");
        cancel.addActionListener(event -> dispose());
        JButton save = Ui.primary("Lưu");
        save.addActionListener(event -> trySave());
        JPanel buttons = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
        buttons.add(cancel);
        buttons.add(save);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        getRootPane().setDefaultButton(save);
    }

    FormDialog text(String key, String label, String value) {
        JTextField field = new JTextField(value == null ? "" : value, 28);
        return add(key, label, field, field);
    }

    FormDialog readOnly(String label, String value) {
        JTextField field = new JTextField(value == null ? "" : value, 28);
        field.setEditable(false);
        return add("_ro" + row, label, field, field);
    }

    FormDialog number(String key, String label, long value) {
        return text(key, label, Long.toString(value));
    }

    FormDialog area(String key, String label, String value) {
        JTextArea area = new JTextArea(value == null ? "" : value, 3, 28);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        return add(key, label, area, new JScrollPane(area));
    }

    FormDialog check(String key, String label, boolean value) {
        JCheckBox box = new JCheckBox(label, value);
        return add(key, "", box, box);
    }

    @SafeVarargs
    final <T> FormDialog combo(String key, String label, T selected, T... options) {
        JComboBox<T> box = new JComboBox<>(options);
        if (selected != null) box.setSelectedItem(selected);
        return add(key, label, box, box);
    }

    /** Hàm kiểm tra dữ liệu: trả về thông báo lỗi, hoặc null nếu hợp lệ. */
    FormDialog rules(Function<FormDialog, String> validator) {
        this.validator = validator;
        return this;
    }

    boolean open() {
        pack();
        setMinimumSize(new Dimension(Math.max(getWidth(), 520), getHeight()));
        setResizable(false);
        setLocationRelativeTo(getOwner());
        setVisible(true);
        return saved;
    }

    String text(String key) {
        Component input = inputs.get(key);
        if (input instanceof JTextField field) return field.getText().trim();
        if (input instanceof JTextArea area) return area.getText().trim();
        throw new IllegalArgumentException(key);
    }

    long number(String key) {
        String value = text(key).replace(".", "").replace(",", "").replace(" ", "");
        long parsed = Long.parseLong(value);
        if (parsed < 0) throw new NumberFormatException("negative");
        return parsed;
    }

    boolean isNumber(String key) {
        try {
            number(key);
            return true;
        } catch (NumberFormatException error) {
            return false;
        }
    }

    boolean checked(String key) { return ((JCheckBox) inputs.get(key)).isSelected(); }

    Object selected(String key) { return ((JComboBox<?>) inputs.get(key)).getSelectedItem(); }

    private FormDialog add(String key, String label, Component input, Component view) {
        inputs.put(key, input);
        GridBagConstraints left = new GridBagConstraints();
        left.gridx = 0;
        left.gridy = row;
        left.anchor = GridBagConstraints.FIRST_LINE_START;
        left.insets = new Insets(10, 0, 6, 14);
        fields.add(new JLabel(label), left);
        GridBagConstraints right = new GridBagConstraints();
        right.gridx = 1;
        right.gridy = row++;
        right.weightx = 1;
        right.fill = GridBagConstraints.HORIZONTAL;
        right.insets = new Insets(6, 0, 6, 0);
        fields.add(view, right);
        return this;
    }

    private void trySave() {
        String error = validator.apply(this);
        if (error != null) {
            JOptionPane.showMessageDialog(this, error, "Kiểm tra dữ liệu", JOptionPane.WARNING_MESSAGE);
            return;
        }
        saved = true;
        dispose();
    }
}
