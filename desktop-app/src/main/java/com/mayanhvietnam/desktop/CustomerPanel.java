package com.mayanhvietnam.desktop;

import com.formdev.flatlaf.FlatClientProperties;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** Quản lý tài khoản khách hàng & nhân sự: tạo mới, phân quyền, đặt lại mật khẩu và xem lịch sử mua hàng. */
final class CustomerPanel extends CrudPanel<Customer> {
    private static final String CUSTOMER = "Khách hàng";
    private static final String STAFF = "Nhân viên";
    private static final String ADMIN = "Quản trị viên";

    CustomerPanel(AppContext ctx) {
        this(ctx, true);
    }

    CustomerPanel(AppContext ctx, boolean editable) {
        super(ctx,
                editable ? "Khách hàng & Nhân viên" : "Tra cứu khách hàng",
                editable ? "Tài khoản đăng ký, tạo tài khoản nhân sự, cấp quyền, đặt lại mật khẩu và lịch sử mua hàng"
                        : "Tra cứu thông tin liên hệ và lịch sử mua hàng của khách",
                "tài khoản", List.of(
                new Ui.Column<Customer>("Họ tên", String.class, c -> c.fullName),
                new Ui.Column<Customer>("Email", String.class, c -> c.email),
                new Ui.Column<Customer>("Điện thoại", String.class, c -> c.phone),
                new Ui.Column<Customer>("Vai trò", String.class, c -> Labels.role(c.role)),
                new Ui.Column<Customer>("Số đơn", Integer.class, c -> c.orderCount),
                new Ui.Column<Customer>("Tổng chi tiêu", Ui.Money.class, c -> new Ui.Money(c.totalSpent)),
                new Ui.Column<Customer>("Ngày tạo", Ui.DateTime.class, c -> Ui.DateTime.of(c.createdAt))), editable, false);
        Ui.setWidths(table, 200, 230, 120, 110, 70, 140, 130);
        if (editable) {
            JButton createBtn = Ui.primary("+  Thêm tài khoản");
            createBtn.addActionListener(event -> openCreateDialog());
            addHeaderAction(createBtn);

            JButton resetPassBtn = button("Đặt lại mật khẩu");
            resetPassBtn.addActionListener(event -> openResetPasswordDialog());
            addHeaderAction(resetPassBtn);
        }
        JButton history = button("Lịch sử mua hàng");
        history.addActionListener(event -> showHistory());
        addHeaderAction(history);
    }

    @Override
    protected List<Customer> load() throws Exception {
        List<Customer> customers = ctx.client().loadCustomers();
        List<Order> orders = ctx.client().loadOrders();
        Map<String, Customer> byId = new HashMap<>();
        for (Customer c : customers) byId.put(c.id, c);
        for (Order o : orders) {
            Customer c = o.userId == null ? null : byId.get(o.userId);
            if (c == null) continue;
            c.orders.add(o);
            c.orderCount++;
            if (o.countsAsRevenue()) c.totalSpent += o.totalAmount;
        }
        return customers;
    }

    @Override
    protected void save(Customer item) throws Exception { ctx.client().saveCustomer(item); }

    @Override
    protected String displayName(Customer item) { return item.fullName; }

    @Override
    protected Customer openEditor(Customer existing) {
        if (existing == null) return null;
        boolean self = existing.id.equals(ctx.client().currentUserId());
        String currentRoleLabel = "admin".equals(existing.role) ? ADMIN : "staff".equals(existing.role) ? STAFF : CUSTOMER;
        FormDialog form = new FormDialog(this, "Sửa thông tin & phân quyền tài khoản")
                .readOnly("Email", existing.email)
                .combo("salutation", "Xưng hô", existing.salutation, "Anh", "Chị")
                .text("name", "Họ tên", existing.fullName)
                .text("phone", "Điện thoại", existing.phone)
                .area("address", "Địa chỉ mặc định", existing.defaultAddress)
                .combo("role", "Vai trò", currentRoleLabel, CUSTOMER, STAFF, ADMIN)
                .rules(f -> {
                    if (f.text("name").isEmpty()) return "Hãy nhập họ tên.";
                    if (!f.text("phone").isEmpty() && !f.text("phone").matches("[0-9 .+()-]{8,20}")) return "Số điện thoại không hợp lệ.";
                    if (self && !ADMIN.equals(f.selected("role"))) return "Không thể tự thu hồi quyền quản trị của tài khoản đang đăng nhập.";
                    return null;
                });
        if (!form.open()) return null;
        Customer result = new Customer();
        result.id = existing.id;
        result.salutation = (String) form.selected("salutation");
        result.fullName = form.text("name");
        result.phone = form.text("phone");
        result.defaultAddress = form.text("address");
        Object picked = form.selected("role");
        result.role = ADMIN.equals(picked) ? "admin" : STAFF.equals(picked) ? "staff" : "customer";
        return result;
    }

    private void openCreateDialog() {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "Tạo tài khoản Khách hàng / Nhân sự mới", JDialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));

        JTextField email = new JTextField(26);
        JPasswordField pass = new JPasswordField(26);
        JComboBox<String> sal = new JComboBox<>(new String[] {"Anh", "Chị"});
        JTextField name = new JTextField(26);
        JTextField phone = new JTextField(26);
        JTextField address = new JTextField(26);
        JComboBox<String> roleBox = new JComboBox<>(new String[] {STAFF, CUSTOMER, ADMIN});
        Ui.styleField(email); Ui.styleField(pass); Ui.styleField(name); Ui.styleField(phone); Ui.styleField(address);
        pass.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true;");

        JPanel form = new JPanel(new GridBagLayout());
        int r = 0;
        addFieldRow(form, r++, "Email đăng nhập *", email);
        addFieldRow(form, r++, "Mật khẩu khởi tạo *", pass);
        addFieldRow(form, r++, "Vai trò *", roleBox);
        addFieldRow(form, r++, "Xưng hô", sal);
        addFieldRow(form, r++, "Họ và tên *", name);
        addFieldRow(form, r++, "Số điện thoại", phone);
        addFieldRow(form, r++, "Địa chỉ mặc định", address);
        root.add(form, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton cancel = new JButton("Hủy");
        JButton save = Ui.primary("Tạo tài khoản");
        cancel.addActionListener(e -> dialog.dispose());
        save.addActionListener(e -> {
            String em = email.getText().trim();
            char[] pwArr = pass.getPassword();
            String pw = new String(pwArr);
            Arrays.fill(pwArr, '\0');
            String nm = name.getText().trim();
            String ph = phone.getText().trim();
            if (em.isEmpty() || !em.contains("@") || !em.contains(".")) {
                JOptionPane.showMessageDialog(dialog, "Email không hợp lệ.", "Kiểm tra lại", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (pw.length() < 6) {
                JOptionPane.showMessageDialog(dialog, "Mật khẩu khởi tạo cần tối thiểu 6 ký tự.", "Kiểm tra lại", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (nm.isEmpty()) {
                JOptionPane.showMessageDialog(dialog, "Vui lòng nhập họ và tên.", "Kiểm tra lại", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (!ph.isEmpty() && !ph.matches("[0-9 .+()-]{8,20}")) {
                JOptionPane.showMessageDialog(dialog, "Số điện thoại không hợp lệ.", "Kiểm tra lại", JOptionPane.WARNING_MESSAGE);
                return;
            }
            Object picked = roleBox.getSelectedItem();
            String roleCode = ADMIN.equals(picked) ? "admin" : STAFF.equals(picked) ? "staff" : "customer";
            dialog.dispose();
            ctx.runAsync("Đang tạo tài khoản " + em,
                    () -> ctx.client().adminCreateUser(em, pw, (String) sal.getSelectedItem(), nm, ph, address.getText().trim(), roleCode),
                    created -> {
                        ctx.dataChanged();
                        reload();
                        ctx.info("Đã tạo tài khoản " + created.email + " (" + Labels.role(created.role) + ") thành công!");
                    });
        });
        actions.add(cancel);
        actions.add(save);
        root.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void openResetPasswordDialog() {
        Customer c = selected();
        if (c == null) { ctx.warn("Chọn tài khoản cần đặt lại mật khẩu trước."); return; }

        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "Đặt lại mật khẩu - " + c.email, JDialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));

        JPasswordField newPass = new JPasswordField(24);
        JPasswordField confirmPass = new JPasswordField(24);
        Ui.styleField(newPass); Ui.styleField(confirmPass);
        Ui.placeholder(newPass, "Tối thiểu 6 ký tự");
        Ui.placeholder(confirmPass, "Nhập lại mật khẩu mới");
        newPass.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true;");
        confirmPass.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true;");

        JPanel form = new JPanel(new GridBagLayout());
        int r = 0;
        addFieldRow(form, r++, "Tài khoản", new JLabel("<html><b>" + c.fullName + "</b> (" + c.email + ")</html>"));
        addFieldRow(form, r++, "Mật khẩu mới *", newPass);
        addFieldRow(form, r++, "Nhập lại mật khẩu *", confirmPass);
        root.add(form, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton cancel = new JButton("Hủy");
        JButton save = Ui.primary("Cập nhật mật khẩu");
        cancel.addActionListener(e -> dialog.dispose());
        save.addActionListener(e -> {
            char[] p1 = newPass.getPassword();
            char[] p2 = confirmPass.getPassword();
            String pw = new String(p1);
            String cfm = new String(p2);
            Arrays.fill(p1, '\0');
            Arrays.fill(p2, '\0');
            if (pw.length() < 6) {
                JOptionPane.showMessageDialog(dialog, "Mật khẩu mới cần tối thiểu 6 ký tự.", "Kiểm tra lại", JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (!pw.equals(cfm)) {
                JOptionPane.showMessageDialog(dialog, "Mật khẩu nhập lại không khớp.", "Kiểm tra lại", JOptionPane.WARNING_MESSAGE);
                return;
            }
            dialog.dispose();
            ctx.runAsync("Đang đặt lại mật khẩu cho " + c.email, () -> {
                ctx.client().adminResetUserPassword(c.id, pw);
                return null;
            }, ignored -> {
                ctx.setStatus("Đã đặt lại mật khẩu cho " + c.email);
                ctx.info("Đã đặt lại mật khẩu thành công cho tài khoản " + c.email + ".");
            });
        });
        confirmPass.addActionListener(e -> save.doClick());
        actions.add(cancel);
        actions.add(save);
        root.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private static void addFieldRow(JPanel panel, int row, String label, java.awt.Component comp) {
        GridBagConstraints left = new GridBagConstraints();
        left.gridx = 0; left.gridy = row; left.anchor = GridBagConstraints.WEST;
        left.insets = new Insets(6, 0, 6, 12);
        panel.add(new JLabel(label), left);
        GridBagConstraints right = new GridBagConstraints();
        right.gridx = 1; right.gridy = row; right.weightx = 1; right.fill = GridBagConstraints.HORIZONTAL;
        right.insets = new Insets(6, 0, 6, 0);
        panel.add(comp, right);
    }

    private void showHistory() {
        Customer c = selected();
        if (c == null) { ctx.warn("Chọn khách hàng cần xem lịch sử mua hàng."); return; }
        Ui.ListTableModel<Order> orders = new Ui.ListTableModel<>(List.of(
                new Ui.Column<Order>("Mã đơn", String.class, o -> o.orderCode),
                new Ui.Column<Order>("Ngày đặt", Ui.DateTime.class, o -> Ui.DateTime.of(o.createdAt)),
                new Ui.Column<Order>("Tổng tiền", Ui.Money.class, o -> new Ui.Money(o.totalAmount)),
                new Ui.Column<Order>("Tiền cọc", String.class, o -> Labels.paymentStatus(o.paymentStatus)),
                new Ui.Column<Order>("Trạng thái", String.class, o -> Labels.orderStatus(o.status))));
        orders.setRows(c.orders);
        JTable history = new JTable(orders);
        Ui.styleTable(history);
        history.setAutoCreateRowSorter(true);
        history.getColumnModel().getColumn(4).setCellRenderer(new OrderPanel.StatusRenderer());
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "Lịch sử mua hàng - " + c.fullName, JDialog.ModalityType.APPLICATION_MODAL);
        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        content.add(new JLabel(c.orderCount + " đơn hàng  ·  Tổng chi tiêu (đơn đã xác nhận cọc): " + Ui.money(c.totalSpent)), BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(history);
        scroll.setPreferredSize(new java.awt.Dimension(720, 340));
        content.add(scroll, BorderLayout.CENTER);
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }
}
