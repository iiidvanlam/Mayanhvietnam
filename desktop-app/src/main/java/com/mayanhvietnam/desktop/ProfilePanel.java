package com.mayanhvietnam.desktop;

import com.formdev.flatlaf.FlatClientProperties;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.Arrays;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/** Màn hình thông tin tài khoản cá nhân và đổi mật khẩu (dùng cho Khách hàng, Nhân viên và Quản trị viên). */
final class ProfilePanel extends FeaturePanel {
    private final JTextField email = new JTextField(28);
    private final JTextField role = new JTextField(28);
    private final JComboBox<String> salutation = new JComboBox<>(new String[] {"Anh", "Chị"});
    private final JTextField fullName = new JTextField(28);
    private final JTextField phone = new JTextField(28);
    private final JTextArea address = new JTextArea(4, 28);

    private final JPasswordField currentPassword = new JPasswordField(24);
    private final JPasswordField newPassword = new JPasswordField(24);
    private final JPasswordField confirmPassword = new JPasswordField(24);
    private final JButton changePassBtn = Ui.primary("Cập nhật mật khẩu");

    ProfilePanel(AppContext ctx) {
        super(ctx, "Tài khoản của tôi", "Cập nhật thông tin liên hệ, địa chỉ giao hàng và bảo mật mật khẩu");
        JButton refresh = button("Tải lại");
        addHeaderAction(refresh);

        JPanel grid = new JPanel(new GridLayout(1, 2, 18, 0));
        grid.setOpaque(false);
        grid.add(buildProfileCard());
        grid.add(buildPasswordCard());

        JPanel container = new JPanel(new BorderLayout());
        container.setOpaque(false);
        container.add(grid, BorderLayout.NORTH);
        add(container, BorderLayout.CENTER);

        refresh.addActionListener(event -> reload());
    }

    private JPanel buildProfileCard() {
        JPanel card = Ui.card();
        card.add(Ui.sectionTitle("Thông tin cá nhân"), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        email.setEditable(false);
        role.setEditable(false);
        Ui.styleField(email);
        Ui.styleField(role);
        Ui.styleField(fullName);
        Ui.styleField(phone);
        address.setLineWrap(true);
        address.setWrapStyleWord(true);

        int r = 0;
        addRow(form, r++, "Email đăng nhập", email);
        addRow(form, r++, "Vai trò tài khoản", role);
        addRow(form, r++, "Xưng hô", salutation);
        addRow(form, r++, "Họ và tên *", fullName);
        addRow(form, r++, "Số điện thoại", phone);
        addRow(form, r++, "Địa chỉ mặc định", new JScrollPane(address));

        JButton save = Ui.primary("Lưu thông tin");
        save.addActionListener(event -> saveProfile());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actions.setOpaque(false);
        actions.add(save);

        card.add(form, BorderLayout.CENTER);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildPasswordCard() {
        JPanel card = Ui.card();
        card.add(Ui.sectionTitle("Đổi mật khẩu đăng nhập"), BorderLayout.NORTH);

        Ui.styleField(currentPassword);
        Ui.placeholder(currentPassword, "Nhập mật khẩu hiện tại");
        currentPassword.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true;");

        Ui.styleField(newPassword);
        Ui.placeholder(newPassword, "Tối thiểu 6 ký tự");
        newPassword.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true;");

        Ui.styleField(confirmPassword);
        Ui.placeholder(confirmPassword, "Nhập lại mật khẩu mới");
        confirmPassword.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true;");

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        int r = 0;
        addRow(form, r++, "Mật khẩu hiện tại *", currentPassword);
        addRow(form, r++, "Mật khẩu mới *", newPassword);
        addRow(form, r++, "Xác nhận mật khẩu *", confirmPassword);

        JPanel centerWrap = new JPanel(new BorderLayout());
        centerWrap.setOpaque(false);
        centerWrap.add(form, BorderLayout.NORTH);

        changePassBtn.addActionListener(e -> submitPasswordChange());
        confirmPassword.addActionListener(e -> submitPasswordChange());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actions.setOpaque(false);
        actions.add(changePassBtn);

        card.add(centerWrap, BorderLayout.CENTER);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    @Override
    void reload() {
        ctx.runAsync("Đang tải hồ sơ cá nhân", () -> ctx.client().loadMyProfile(), profile -> {
            email.setText(profile.email);
            role.setText(Labels.role(profile.role));
            salutation.setSelectedItem(profile.salutation == null || profile.salutation.isBlank() ? "Anh" : profile.salutation);
            fullName.setText(profile.fullName);
            phone.setText(profile.phone);
            address.setText(profile.defaultAddress);
            ctx.setStatus("Đã tải thông tin tài khoản");
        });
    }

    private void saveProfile() {
        String nameVal = fullName.getText().trim();
        String phoneVal = phone.getText().trim();
        if (nameVal.isEmpty()) { ctx.warn("Vui lòng nhập họ và tên."); return; }
        if (!phoneVal.isEmpty() && !phoneVal.matches("[0-9 .+()-]{8,20}")) {
            ctx.warn("Số điện thoại không hợp lệ.");
            return;
        }
        Customer updated = new Customer();
        updated.salutation = (String) salutation.getSelectedItem();
        updated.fullName = nameVal;
        updated.phone = phoneVal;
        updated.defaultAddress = address.getText().trim();
        ctx.runAsync("Đang lưu thông tin cá nhân", () -> ctx.client().updateMyProfile(updated), session -> {
            if (session != null) ctx.updateSession(session);
            ctx.setStatus("Đã cập nhật thông tin tài khoản");
            ctx.info("Đã lưu thông tin tài khoản thành công.");
        });
    }

    private void submitPasswordChange() {
        char[] curArr = currentPassword.getPassword();
        char[] newArr = newPassword.getPassword();
        char[] cfmArr = confirmPassword.getPassword();
        String curVal = new String(curArr);
        String newVal = new String(newArr);
        String cfmVal = new String(cfmArr);
        Arrays.fill(curArr, '\0');
        Arrays.fill(newArr, '\0');
        Arrays.fill(cfmArr, '\0');

        if (curVal.isEmpty() || newVal.isEmpty()) {
            ctx.warn("Vui lòng nhập đầy đủ mật khẩu hiện tại và mật khẩu mới.");
            return;
        }
        if (newVal.length() < 6) {
            ctx.warn("Mật khẩu mới cần tối thiểu 6 ký tự.");
            return;
        }
        if (!newVal.equals(cfmVal)) {
            ctx.warn("Mật khẩu xác nhận không khớp.");
            return;
        }
        if (newVal.equals(curVal)) {
            ctx.warn("Mật khẩu mới phải khác mật khẩu hiện tại.");
            return;
        }
        ctx.runAsync("Đang cập nhật mật khẩu mới", () -> {
            ctx.client().changePassword(curVal, newVal);
            return null;
        }, ignored -> {
            currentPassword.setText("");
            newPassword.setText("");
            confirmPassword.setText("");
            ctx.setStatus("Đã đổi mật khẩu đăng nhập thành công");
            ctx.info("Đổi mật khẩu thành công! Lần đăng nhập tiếp theo hãy sử dụng mật khẩu mới.");
        });
    }

    private static void addRow(JPanel panel, int row, String label, java.awt.Component field) {
        GridBagConstraints left = new GridBagConstraints();
        left.gridx = 0; left.gridy = row; left.anchor = GridBagConstraints.FIRST_LINE_START;
        left.insets = new Insets(10, 4, 6, 14);
        panel.add(new JLabel(label), left);
        GridBagConstraints right = new GridBagConstraints();
        right.gridx = 1; right.gridy = row; right.weightx = 1; right.fill = GridBagConstraints.HORIZONTAL;
        right.insets = new Insets(6, 0, 6, 4);
        panel.add(field, right);
    }
}
