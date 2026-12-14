package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/** Màn hình giỏ hàng và đặt hàng dành cho Người dùng. */
final class CartPanel extends FeaturePanel {
    private record PaymentOption(String code, String label) {
        @Override public String toString() { return label; }
    }

    private static final PaymentOption[] PAYMENTS = {
            new PaymentOption("COD", "Tiền mặt khi nhận hàng (COD)"),
            new PaymentOption("BANK_TRANSFER", "Chuyển khoản ngân hàng (Mã QR)"),
            new PaymentOption("INSTALLMENT", "Trả góp"),
            new PaymentOption("MOMO_PAYLATER", "MoMo trả sau")
    };

    private final Ui.ListTableModel<CartItem> model = new Ui.ListTableModel<>(List.of(
            new Ui.Column<CartItem>("Ảnh", String.class, CartItem::thumbnailUrl),
            new Ui.Column<CartItem>("Sản phẩm", String.class, CartItem::displayName),
            new Ui.Column<CartItem>("Tình trạng", String.class, CartItem::conditionSummary),
            new Ui.Column<CartItem>("Đơn giá", Ui.Money.class, i -> new Ui.Money(i.unitPrice())),
            new Ui.Column<CartItem>("Giảm giá", Ui.Money.class, i -> new Ui.Money(i.unitDiscount())),
            new Ui.Column<CartItem>("SL", Integer.class, i -> i.quantity),
            new Ui.Column<CartItem>("Thành tiền", Ui.Money.class, i -> new Ui.Money(i.lineTotal()))));
    private final JTable table = new JTable(model);
    private final JButton minus = button("- Giảm SL");
    private final JButton plus = button("+ Tăng SL");
    private final JButton remove = button("Xóa dòng");
    private final JButton clear = button("Xóa giỏ");

    private final JComboBox<String> salutation = new JComboBox<>(new String[] {"Anh", "Chị"});
    private final JTextField customerName = new JTextField(22);
    private final JTextField customerPhone = new JTextField(22);
    private final JTextField customerEmail = new JTextField(22);
    private final JTextArea shippingAddress = new JTextArea(3, 22);
    private final JTextArea note = new JTextArea(2, 22);
    private final JComboBox<PaymentOption> paymentMethod = new JComboBox<>(PAYMENTS);

    private final JLabel subtotalLabel = new JLabel("0 ₫");
    private final JLabel discountLabel = new JLabel("0 ₫");
    private final JLabel totalLabel = new JLabel("0 ₫");
    private final JLabel depositLabel = new JLabel("0 ₫");
    private final JLabel remainingLabel = new JLabel("0 ₫");
    private final JButton placeOrderBtn = Ui.primary("Đặt hàng ngay");

    CartPanel(AppContext ctx) {
        super(ctx, "Giỏ hàng & Đặt hàng", "Kiểm tra sản phẩm đã chọn và hoàn tất thông tin giao hàng");
        JButton backShop = button("← Tiếp tục mua sắm");
        JButton refresh = button("Làm mới");
        addHeaderAction(backShop);
        addHeaderAction(refresh);

        JPanel leftCard = Ui.card();
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toolbar.setOpaque(false);
        toolbar.add(minus); toolbar.add(plus); toolbar.add(remove); toolbar.add(clear);
        leftCard.add(toolbar, BorderLayout.NORTH);
        Ui.styleTable(table);
        table.setRowHeight(56);
        Ui.setWidths(table, 56, 175, 115, 118, 95, 42, 122);
        table.getColumnModel().getColumn(0).setCellRenderer(Ui.thumbRenderer(46));
        leftCard.add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel rightCard = Ui.card();
        rightCard.add(Ui.sectionTitle("Thông tin nhận hàng"), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        Ui.styleField(customerName);
        Ui.styleField(customerPhone);
        Ui.styleField(customerEmail);
        shippingAddress.setLineWrap(true);
        shippingAddress.setWrapStyleWord(true);
        note.setLineWrap(true);
        note.setWrapStyleWord(true);

        int r = 0;
        addRow(form, r++, "Xưng hô", salutation);
        addRow(form, r++, "Họ tên *", customerName);
        addRow(form, r++, "Điện thoại *", customerPhone);
        addRow(form, r++, "Email", customerEmail);
        addRow(form, r++, "Địa chỉ giao", new JScrollPane(shippingAddress));
        addRow(form, r++, "Thanh toán", paymentMethod);
        addRow(form, r++, "Ghi chú", new JScrollPane(note));
        rightCard.add(new JScrollPane(form), BorderLayout.CENTER);

        JPanel summary = new JPanel(new BorderLayout(0, 10));
        summary.setOpaque(false);
        summary.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER),
                BorderFactory.createEmptyBorder(12, 0, 0, 0)));
        JPanel totals = new JPanel(new java.awt.GridLayout(5, 2, 8, 4));
        totals.setOpaque(false);
        totalLabel.setForeground(Ui.ORANGE);
        totalLabel.setFont(totalLabel.getFont().deriveFont(Font.BOLD, 16f));
        depositLabel.setForeground(Ui.BLUE);
        depositLabel.setFont(depositLabel.getFont().deriveFont(Font.BOLD));
        addSummaryRow(totals, "Tạm tính:", subtotalLabel);
        addSummaryRow(totals, "Giảm giá:", discountLabel);
        addSummaryRow(totals, "Tổng thanh toán:", totalLabel);
        addSummaryRow(totals, "Tiền cọc quy định:", depositLabel);
        addSummaryRow(totals, "Còn lại khi nhận:", remainingLabel);
        summary.add(totals, BorderLayout.CENTER);
        summary.add(placeOrderBtn, BorderLayout.SOUTH);
        rightCard.add(summary, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCard, rightCard);
        split.setResizeWeight(0.62);
        split.setBorder(null);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);

        prefillCustomer();
        backShop.addActionListener(event -> ctx.navigate("shop"));
        refresh.addActionListener(event -> reload());
        table.getSelectionModel().addListSelectionListener(event -> { if (!event.getValueIsAdjusting()) updateButtons(); });
        minus.addActionListener(event -> changeQty(-1));
        plus.addActionListener(event -> changeQty(1));
        remove.addActionListener(event -> removeSelected());
        clear.addActionListener(event -> clearAll());
        placeOrderBtn.addActionListener(event -> submitOrder());
        updateSummary();
    }

    private void prefillCustomer() {
        UserSession s = ctx.session();
        if (s == null || s.isGuest()) return;
        salutation.setSelectedItem(s.salutation());
        if (customerName.getText().isBlank()) customerName.setText(s.fullName());
        if (customerPhone.getText().isBlank()) customerPhone.setText(s.phone());
        if (customerEmail.getText().isBlank()) customerEmail.setText(s.email());
        if (shippingAddress.getText().isBlank()) shippingAddress.setText(s.defaultAddress());
    }

    @Override
    void reload() {
        prefillCustomer();
        if (ctx.session().isGuest()) {
            List<CartItem> items = ctx.store().guestCart();
            model.setRows(items);
            updateSummary();
            ctx.setStatus("Giỏ hàng khách vãng lai có " + items.size() + " dòng sản phẩm");
            return;
        }
        ctx.runAsync("Đang tải giỏ hàng", () -> ctx.client().loadCart(), items -> {
            model.setRows(items);
            updateSummary();
            ctx.setStatus("Giỏ hàng có " + items.size() + " dòng sản phẩm");
        });
    }

    private CartItem selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.get(table.convertRowIndexToModel(row));
    }

    private void updateSummary() {
        long subtotal = 0;
        long discount = 0;
        long total = 0;
        for (CartItem item : model.rows()) {
            subtotal += item.unitPrice() * (long) item.quantity;
            discount += item.unitDiscount() * (long) item.quantity;
            total += item.lineTotal();
        }
        long deposit = calculateDeposit(total);
        subtotalLabel.setText(Ui.money(subtotal));
        discountLabel.setText("-" + Ui.money(discount));
        totalLabel.setText(Ui.money(total));
        depositLabel.setText(Ui.money(deposit));
        remainingLabel.setText(Ui.money(Math.max(total - deposit, 0)));
        updateButtons();
    }

    private void updateButtons() {
        CartItem item = selected();
        boolean has = item != null;
        minus.setEnabled(has && !item.isUsed());
        plus.setEnabled(has && !item.isUsed());
        remove.setEnabled(has);
        clear.setEnabled(!model.rows().isEmpty());
        placeOrderBtn.setEnabled(!model.rows().isEmpty());
    }

    private void changeQty(int delta) {
        CartItem item = selected();
        if (item == null || item.isUsed()) return;
        int next = item.quantity + delta;
        if (delta > 0 && next > item.maxStock()) {
            ctx.warn("Sản phẩm chỉ còn " + item.maxStock() + " máy trong kho.");
            return;
        }
        if (ctx.session().isGuest()) {
            ctx.store().updateGuestCartQty(item.id, next);
            reload();
            return;
        }
        ctx.runAsync("Đang cập nhật giỏ hàng", () -> {
            ctx.client().updateCartQuantity(item.id, next);
            return null;
        }, ignored -> reload());
    }

    private void removeSelected() {
        CartItem item = selected();
        if (item == null) return;
        if (ctx.session().isGuest()) {
            ctx.store().removeGuestCartItem(item.id);
            reload();
            return;
        }
        ctx.runAsync("Đang xóa khỏi giỏ hàng", () -> {
            ctx.client().removeCartItem(item.id);
            return null;
        }, ignored -> reload());
    }

    private void clearAll() {
        if (model.rows().isEmpty()) return;
        if (!confirm("Xóa toàn bộ sản phẩm trong giỏ hàng?")) return;
        if (ctx.session().isGuest()) {
            ctx.store().clearGuestCart();
            reload();
            return;
        }
        ctx.runAsync("Đang xóa giỏ hàng", () -> {
            ctx.client().clearCart();
            return null;
        }, ignored -> reload());
    }

    private void submitOrder() {
        if (model.rows().isEmpty()) { ctx.warn("Giỏ hàng đang trống."); return; }
        String name = customerName.getText().trim();
        String phone = customerPhone.getText().trim();
        if (name.isEmpty() || phone.isEmpty()) {
            ctx.warn("Vui lòng nhập đầy đủ Họ tên và Số điện thoại người nhận.");
            return;
        }
        if (!phone.matches("[0-9 .+()-]{8,20}")) {
            ctx.warn("Số điện thoại không hợp lệ.");
            return;
        }
        PaymentOption payment = (PaymentOption) paymentMethod.getSelectedItem();
        String sal = (String) salutation.getSelectedItem();
        String email = customerEmail.getText().trim();
        String address = shippingAddress.getText().trim();
        String noteText = note.getText().trim();
        List<CartItem> items = List.copyOf(model.rows());

        if (!confirm("Xác nhận đặt đơn hàng với tổng thanh toán " + totalLabel.getText() + "?")) return;
        ctx.runAsync("Đang gửi đơn hàng", () -> ctx.client().placeOrder(
                sal, name, phone, email, address, noteText, payment.code(), items), result -> {
            note.setText("");
            if (ctx.session().isGuest()) ctx.store().clearGuestCart();
            ctx.dataChanged();
            reload();
            new OrderSuccessDialog(this, ctx, result).setVisible(true);
        });
    }

    /** Công thức tính tiền cọc theo bậc áp dụng thống nhất cho đơn hàng trực tuyến và POS. */
    static long calculateDeposit(long total) {
        if (total <= 0) return 0;
        if (total < 100_000L) return total;
        if (total < 5_000_000L) return Math.min(Math.max(((total * 10 + 50_000L) / 100_000L) * 1000L, 100_000L), total);
        if (total < 30_000_000L) return Math.min(Math.min(Math.max(((total * 15 + 50_000L) / 100_000L) * 1000L, 500_000L), 3_000_000L), total);
        return Math.min(Math.min(Math.max(((total * 20 + 50_000L) / 100_000L) * 1000L, 3_000_000L), 5_000_000L), total);
    }

    private static void addSummaryRow(JPanel panel, String label, JLabel value) {
        JLabel left = new JLabel(label);
        left.setForeground(Ui.MUTED);
        value.setHorizontalAlignment(JLabel.RIGHT);
        panel.add(left);
        panel.add(value);
    }

    private static void addRow(JPanel panel, int row, String label, java.awt.Component field) {
        GridBagConstraints left = new GridBagConstraints();
        left.gridx = 0; left.gridy = row; left.anchor = GridBagConstraints.FIRST_LINE_START;
        left.insets = new Insets(8, 4, 4, 10);
        JLabel lbl = new JLabel(label);
        lbl.setForeground(Color.DARK_GRAY);
        panel.add(lbl, left);
        GridBagConstraints right = new GridBagConstraints();
        right.gridx = 1; right.gridy = row; right.weightx = 1; right.fill = GridBagConstraints.HORIZONTAL;
        right.insets = new Insets(4, 0, 4, 4);
        panel.add(field, right);
    }
}
