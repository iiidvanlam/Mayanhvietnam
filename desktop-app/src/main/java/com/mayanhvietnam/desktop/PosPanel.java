package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.print.PrinterException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.table.TableRowSorter;

/** Màn hình bán hàng tại quầy (POS) dành cho Nhân viên & Quản trị viên. */
final class PosPanel extends FeaturePanel {
    private record PaymentOption(String code, String label) {
        @Override public String toString() { return label; }
    }

    private record CustomerChoice(Customer customer) {
        @Override public String toString() {
            if (customer == null) return "(Khách lẻ mua tại quầy)";
            String phone = customer.phone == null || customer.phone.isBlank() ? "" : " - " + customer.phone;
            return customer.fullName + phone + " (" + customer.email + ")";
        }
    }

    private static final PaymentOption[] PAYMENTS = {
            new PaymentOption("COD", "Tiền mặt tại quầy"),
            new PaymentOption("BANK_TRANSFER", "Chuyển khoản ngân hàng"),
            new PaymentOption("INSTALLMENT", "Trả góp"),
            new PaymentOption("MOMO_PAYLATER", "MoMo trả sau")
    };

    private final Ui.ListTableModel<Product> productModel = new Ui.ListTableModel<>(List.of(
            new Ui.Column<Product>("Ảnh", String.class, p -> p.thumbnailUrl),
            new Ui.Column<Product>("SKU", String.class, p -> p.sku),
            new Ui.Column<Product>("Sản phẩm mới", String.class, p -> p.name),
            new Ui.Column<Product>("Giá bán", Ui.Money.class, p -> new Ui.Money(p.effectivePrice())),
            new Ui.Column<Product>("Tồn kho", Integer.class, p -> p.stockQuantity)));
    private final JTable productTable = new JTable(productModel);
    private final TableRowSorter<Ui.ListTableModel<Product>> productSorter = new TableRowSorter<>(productModel);

    private final Ui.ListTableModel<UsedUnit> usedModel = new Ui.ListTableModel<>(List.of(
            new Ui.Column<UsedUnit>("Ảnh", String.class, u -> u.product == null ? "" : u.product.thumbnailUrl),
            new Ui.Column<UsedUnit>("Sản phẩm", String.class, UsedUnit::productName),
            new Ui.Column<UsedUnit>("Phân hạng", String.class, u -> u.conditionGrade),
            new Ui.Column<UsedUnit>("Chi nhánh", String.class, UsedUnit::branchName),
            new Ui.Column<UsedUnit>("Serial", String.class, u -> u.serialNumber),
            new Ui.Column<UsedUnit>("Giá bán", Ui.Money.class, u -> new Ui.Money(u.price))));
    private final JTable usedTable = new JTable(usedModel);
    private final TableRowSorter<Ui.ListTableModel<UsedUnit>> usedSorter = new TableRowSorter<>(usedModel);

    private final List<DatabaseClient.PosLine> lines = new ArrayList<>();
    private final Ui.ListTableModel<DatabaseClient.PosLine> billModel = new Ui.ListTableModel<>(List.of(
            new Ui.Column<DatabaseClient.PosLine>("Sản phẩm", String.class, DatabaseClient.PosLine::productName),
            new Ui.Column<DatabaseClient.PosLine>("Loại", String.class, DatabaseClient.PosLine::conditionLabel),
            new Ui.Column<DatabaseClient.PosLine>("Đơn giá", Ui.Money.class, l -> new Ui.Money(l.unitPrice())),
            new Ui.Column<DatabaseClient.PosLine>("SL", Integer.class, DatabaseClient.PosLine::quantity),
            new Ui.Column<DatabaseClient.PosLine>("Thành tiền", Ui.Money.class, l -> new Ui.Money(l.lineTotal()))));
    private final JTable billTable = new JTable(billModel);

    private final JTextField search = searchField("Tìm nhanh sản phẩm theo tên, SKU hoặc serial...");
    private final JComboBox<CustomerChoice> customerPicker = new JComboBox<>();
    private final JComboBox<String> salutation = new JComboBox<>(new String[] {"Anh", "Chị"});
    private final JTextField customerName = new JTextField(20);
    private final JTextField customerPhone = new JTextField(20);
    private final JTextField customerEmail = new JTextField(20);
    private final JTextField address = new JTextField(20);
    private final JTextField note = new JTextField(20);
    private final JComboBox<PaymentOption> paymentMethod = new JComboBox<>(PAYMENTS);
    private final JCheckBox markPaid = new JCheckBox("Đã thu đủ tiền tại quầy (Hoàn tất đơn ngay)", true);
    private final JLabel totalLabel = new JLabel("0 ₫");
    private final JButton createOrderBtn = Ui.primary("Tạo đơn & In hóa đơn");
    private boolean updatingPicker;

    PosPanel(AppContext ctx) {
        super(ctx, "Bán hàng tại quầy (POS)", "Chọn sản phẩm, lập hóa đơn cho khách và tự động trừ tồn kho");
        JButton refresh = button("Làm mới kho");
        addHeaderAction(refresh);

        // Cột trái: Danh sách hàng mới & máy cũ
        JPanel leftCard = Ui.card();
        JPanel leftTop = new JPanel(new BorderLayout(8, 0));
        leftTop.setOpaque(false);
        leftTop.add(search, BorderLayout.CENTER);
        JButton addSelected = Ui.primary("+ Thêm vào phiếu");
        leftTop.add(addSelected, BorderLayout.EAST);
        leftCard.add(leftTop, BorderLayout.NORTH);

        Ui.styleTable(productTable);
        productTable.setRowHeight(52);
        productTable.setRowSorter(productSorter);
        productSorter.setSortable(0, false);
        Ui.setWidths(productTable, 56, 85, 225, 110, 60);
        productTable.getColumnModel().getColumn(0).setCellRenderer(Ui.thumbRenderer(42));
        Ui.styleTable(usedTable);
        usedTable.setRowHeight(52);
        usedTable.setRowSorter(usedSorter);
        usedSorter.setSortable(0, false);
        Ui.setWidths(usedTable, 56, 170, 95, 95, 78, 100);
        usedTable.getColumnModel().getColumn(0).setCellRenderer(Ui.thumbRenderer(42));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Hàng mới trong kho", new JScrollPane(productTable));
        tabs.addTab("Máy cũ có sẵn", new JScrollPane(usedTable));
        leftCard.add(tabs, BorderLayout.CENTER);

        // Cột phải: Phiếu bán hàng & thông tin khách
        JPanel rightCard = Ui.card();
        JPanel billHeader = new JPanel(new BorderLayout());
        billHeader.setOpaque(false);
        billHeader.add(Ui.sectionTitle("Phiếu bán hàng"), BorderLayout.WEST);
        JPanel billActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        billActions.setOpaque(false);
        JButton minus = button("- SL");
        JButton plus = button("+ SL");
        JButton remove = button("Xóa dòng");
        JButton clear = button("Làm trống");
        billActions.add(minus); billActions.add(plus); billActions.add(remove); billActions.add(clear);
        billHeader.add(billActions, BorderLayout.EAST);
        rightCard.add(billHeader, BorderLayout.NORTH);

        Ui.styleTable(billTable);
        Ui.setWidths(billTable, 190, 95, 100, 42, 110);
        JScrollPane billScroll = new JScrollPane(billTable);
        billScroll.setPreferredSize(new java.awt.Dimension(440, 190));

        JPanel customerForm = new JPanel(new GridBagLayout());
        customerForm.setOpaque(false);
        customerForm.setBorder(BorderFactory.createEmptyBorder(10, 0, 6, 0));
        Ui.styleField(customerName);
        Ui.styleField(customerPhone);
        Ui.styleField(customerEmail);
        Ui.styleField(address);
        Ui.styleField(note);
        markPaid.setOpaque(false);

        int r = 0;
        addRow(customerForm, r++, "Khách có sẵn", customerPicker);
        addRow(customerForm, r++, "Xưng hô", salutation);
        addRow(customerForm, r++, "Tên khách *", customerName);
        addRow(customerForm, r++, "Điện thoại *", customerPhone);
        addRow(customerForm, r++, "Email", customerEmail);
        addRow(customerForm, r++, "Địa chỉ / nhận", address);
        addRow(customerForm, r++, "Thanh toán", paymentMethod);
        addRow(customerForm, r++, "Ghi chú", note);
        addRow(customerForm, r++, "", markPaid);

        JPanel rightBody = new JPanel(new BorderLayout(0, 8));
        rightBody.setOpaque(false);
        rightBody.add(billScroll, BorderLayout.CENTER);
        rightBody.add(customerForm, BorderLayout.SOUTH);
        rightCard.add(rightBody, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER),
                BorderFactory.createEmptyBorder(10, 0, 0, 0)));
        JPanel totalBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        totalBox.setOpaque(false);
        JLabel lbl = new JLabel("Tổng cộng:");
        lbl.setForeground(Ui.MUTED);
        lbl.setFont(lbl.getFont().deriveFont(Font.BOLD, 14f));
        totalLabel.setForeground(Ui.ORANGE);
        totalLabel.setFont(totalLabel.getFont().deriveFont(Font.BOLD, 19f));
        totalBox.add(lbl);
        totalBox.add(totalLabel);
        footer.add(totalBox, BorderLayout.WEST);
        footer.add(createOrderBtn, BorderLayout.EAST);
        rightCard.add(footer, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCard, rightCard);
        split.setResizeWeight(0.5);
        split.setBorder(null);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);

        onTextChange(search, this::filterCatalog);
        refresh.addActionListener(event -> reload());
        addSelected.addActionListener(event -> {
            if (tabs.getSelectedIndex() == 0) addSelectedNewProduct();
            else addSelectedUsedUnit();
        });
        onDoubleClick(productTable, this::addSelectedNewProduct);
        onDoubleClick(usedTable, this::addSelectedUsedUnit);
        minus.addActionListener(event -> adjustBillQty(-1));
        plus.addActionListener(event -> adjustBillQty(1));
        remove.addActionListener(event -> removeBillLine());
        clear.addActionListener(event -> { lines.clear(); refreshBill(); });
        customerPicker.addActionListener(event -> onPickCustomer());
        createOrderBtn.addActionListener(event -> submitPosOrder());
        refreshBill();
    }

    @Override
    void reload() {
        ctx.runAsync("Đang tải dữ liệu bán hàng", () -> new Object[] {
                ctx.client().loadActiveProducts(),
                ctx.client().loadAllAvailableUsedUnits(),
                ctx.client().loadCustomers()
        }, result -> {
            @SuppressWarnings("unchecked") List<Product> products = (List<Product>) result[0];
            @SuppressWarnings("unchecked") List<UsedUnit> usedUnits = (List<UsedUnit>) result[1];
            @SuppressWarnings("unchecked") List<Customer> customers = (List<Customer>) result[2];
            productModel.setRows(products.stream().filter(p -> p.stockQuantity > 0).toList());
            usedModel.setRows(usedUnits);
            updatingPicker = true;
            customerPicker.removeAllItems();
            customerPicker.addItem(new CustomerChoice(null));
            for (Customer c : customers) customerPicker.addItem(new CustomerChoice(c));
            updatingPicker = false;
            filterCatalog();
            ctx.setStatus("Sẵn sàng bán hàng  ·  " + productModel.getRowCount() + " mẫu hàng mới, " + usedModel.getRowCount() + " máy cũ");
        });
    }

    private void filterCatalog() {
        String q = search.getText().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            productSorter.setRowFilter(null);
            usedSorter.setRowFilter(null);
        } else {
            productSorter.setRowFilter(new RowFilter<>() {
                @Override public boolean include(Entry<? extends Ui.ListTableModel<Product>, ? extends Integer> e) {
                    Product p = e.getModel().get(e.getIdentifier());
                    return (p.sku + " " + p.name + " " + p.brandName()).toLowerCase(Locale.ROOT).contains(q);
                }
            });
            usedSorter.setRowFilter(new RowFilter<>() {
                @Override public boolean include(Entry<? extends Ui.ListTableModel<UsedUnit>, ? extends Integer> e) {
                    UsedUnit u = e.getModel().get(e.getIdentifier());
                    return (u.productName() + " " + u.conditionGrade + " " + u.serialNumber + " " + u.branchName()).toLowerCase(Locale.ROOT).contains(q);
                }
            });
        }
    }

    private void onPickCustomer() {
        if (updatingPicker) return;
        CustomerChoice choice = (CustomerChoice) customerPicker.getSelectedItem();
        if (choice == null || choice.customer() == null) return;
        Customer c = choice.customer();
        salutation.setSelectedItem(c.salutation == null || c.salutation.isBlank() ? "Anh" : c.salutation);
        customerName.setText(c.fullName);
        customerPhone.setText(c.phone);
        customerEmail.setText(c.email);
        address.setText(c.defaultAddress);
    }

    private void addSelectedNewProduct() {
        int row = productTable.getSelectedRow();
        if (row < 0) { ctx.warn("Chọn một sản phẩm mới trong danh sách bên trái."); return; }
        Product p = productModel.get(productTable.convertRowIndexToModel(row));
        if (p.effectivePrice() <= 0) {
            ctx.warn("Sản phẩm \"" + p.name + "\" chưa có giá bán hợp lệ, vui lòng cập nhật giá trước khi lập đơn.");
            return;
        }
        for (int i = 0; i < lines.size(); i++) {
            DatabaseClient.PosLine line = lines.get(i);
            if (line.usedUnitId() == null && line.productId() == p.id) {
                if (line.quantity() + 1 > p.stockQuantity) {
                    ctx.warn("Sản phẩm \"" + p.name + "\" chỉ còn " + p.stockQuantity + " máy trong kho.");
                    return;
                }
                lines.set(i, new DatabaseClient.PosLine(line.productId(), null, line.productName(), line.conditionLabel(),
                        line.unitPrice(), line.unitDiscount(), line.quantity() + 1));
                refreshBill();
                return;
            }
        }
        lines.add(new DatabaseClient.PosLine(p.id, null, p.name, "Hàng mới", p.officialPrice, p.cashDiscount, 1));
        refreshBill();
    }

    private void addSelectedUsedUnit() {
        int row = usedTable.getSelectedRow();
        if (row < 0) { ctx.warn("Chọn một máy cũ trong danh sách bên trái."); return; }
        UsedUnit u = usedModel.get(usedTable.convertRowIndexToModel(row));
        for (DatabaseClient.PosLine line : lines) {
            if (line.usedUnitId() != null && line.usedUnitId() == u.id) {
                ctx.warn("Máy cũ này đã được thêm vào phiếu.");
                return;
            }
        }
        lines.add(new DatabaseClient.PosLine(u.productId, u.id, u.productName(), "Máy cũ (" + u.conditionGrade + ")", u.price, 0, 1));
        refreshBill();
    }

    private void adjustBillQty(int delta) {
        int row = billTable.getSelectedRow();
        if (row < 0) return;
        int idx = billTable.convertRowIndexToModel(row);
        DatabaseClient.PosLine line = lines.get(idx);
        if (line.usedUnitId() != null) { ctx.warn("Máy cũ có số lượng cố định là 1."); return; }
        int next = line.quantity() + delta;
        if (next <= 0) {
            lines.remove(idx);
        } else {
            for (Product p : productModel.rows()) {
                if (p.id == line.productId() && next > p.stockQuantity) {
                    ctx.warn("Sản phẩm chỉ còn " + p.stockQuantity + " máy trong kho.");
                    return;
                }
            }
            lines.set(idx, new DatabaseClient.PosLine(line.productId(), null, line.productName(), line.conditionLabel(),
                    line.unitPrice(), line.unitDiscount(), next));
        }
        refreshBill();
    }

    private void removeBillLine() {
        int row = billTable.getSelectedRow();
        if (row < 0) return;
        lines.remove(billTable.convertRowIndexToModel(row));
        refreshBill();
    }

    private void refreshBill() {
        billModel.setRows(List.copyOf(lines));
        long total = 0;
        for (DatabaseClient.PosLine line : lines) total += line.lineTotal();
        totalLabel.setText(Ui.money(total));
        createOrderBtn.setEnabled(!lines.isEmpty());
    }

    private void submitPosOrder() {
        if (lines.isEmpty()) { ctx.warn("Chưa có sản phẩm nào trong phiếu bán hàng."); return; }
        String name = customerName.getText().trim();
        String phone = customerPhone.getText().trim();
        if (name.isEmpty() || phone.isEmpty()) {
            ctx.warn("Vui lòng nhập Tên khách và Số điện thoại.");
            return;
        }
        if (!phone.matches("[0-9 .+()-]{8,20}")) {
            ctx.warn("Số điện thoại không hợp lệ.");
            return;
        }
        CustomerChoice choice = (CustomerChoice) customerPicker.getSelectedItem();
        String customerId = choice == null || choice.customer() == null ? null : choice.customer().id;
        String sal = (String) salutation.getSelectedItem();
        String emailVal = customerEmail.getText().trim();
        String addrVal = address.getText().trim();
        String noteVal = note.getText().trim();
        PaymentOption payment = (PaymentOption) paymentMethod.getSelectedItem();
        boolean paidNow = markPaid.isSelected();
        List<DatabaseClient.PosLine> snapshot = List.copyOf(lines);

        String actionDesc = paidNow ? "Tạo đơn & thu đủ " + totalLabel.getText() + " tại quầy?" : "Tạo đơn chờ xác nhận (" + totalLabel.getText() + ")?";
        if (!confirm(actionDesc)) return;

        ctx.runAsync("Đang tạo đơn hàng tại quầy", () -> ctx.client().createPosOrder(
                customerId, sal, name, phone, emailVal, addrVal, noteVal, payment.code(), snapshot, paidNow), result -> {
            lines.clear();
            customerName.setText("");
            customerPhone.setText("");
            customerEmail.setText("");
            address.setText("");
            note.setText("");
            if (customerPicker.getItemCount() > 0) customerPicker.setSelectedIndex(0);
            refreshBill();
            ctx.dataChanged();
            reload();
            showReceipt(result, sal + " " + name, phone, payment.label(), snapshot);
        });
    }

    private void showReceipt(DatabaseClient.OrderResult res, String customer, String phone, String payment, List<DatabaseClient.PosLine> items) {
        StringBuilder text = new StringBuilder();
        text.append("            MÁY ẢNH VIỆT NAM\n");
        text.append("         HÓA ĐƠN BÁN HÀNG TẠI QUẦY\n");
        text.append("==========================================\n");
        text.append("Mã đơn: ").append(res.orderCode()).append('\n');
        text.append("Nhân viên lập: ").append(ctx.session().displayName()).append('\n');
        text.append("Khách hàng: ").append(customer).append("  ·  ").append(phone).append('\n');
        text.append("Thanh toán: ").append(payment).append('\n');
        text.append("Trạng thái: ").append(Labels.orderStatus(res.status()))
                .append(" (").append(Labels.paymentStatus(res.paymentStatus())).append(")\n");
        text.append("------------------------------------------\n");
        for (DatabaseClient.PosLine item : items) {
            text.append("- ").append(item.productName()).append(" [").append(item.conditionLabel()).append("]\n");
            text.append("    ").append(item.quantity()).append(" x ").append(Ui.money(item.unitPrice()));
            if (item.unitDiscount() > 0) text.append(" (giảm ").append(Ui.money(item.unitDiscount())).append(')');
            text.append(" = ").append(Ui.money(item.lineTotal())).append('\n');
        }
        text.append("------------------------------------------\n");
        text.append("TỔNG CỘNG: ").append(Ui.money(res.totalAmount())).append('\n');
        if (res.remainingAmount() > 0) {
            text.append("Tiền cọc quy định: ").append(Ui.money(res.depositAmount())).append('\n');
            text.append("Còn phải thu: ").append(Ui.money(res.remainingAmount())).append('\n');
        }
        text.append("\n        Cảm ơn quý khách đã mua hàng!\n");

        JTextArea area = new JTextArea(text.toString(), 24, 46);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "Hóa đơn " + res.orderCode(), JDialog.ModalityType.APPLICATION_MODAL);
        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(new JScrollPane(area), BorderLayout.CENTER);
        JButton print = Ui.primary("In hóa đơn");
        JButton close = new JButton("Đóng");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(close); buttons.add(print);
        content.add(buttons, BorderLayout.SOUTH);
        close.addActionListener(event -> dialog.dispose());
        print.addActionListener(event -> {
            try { area.print(); } catch (PrinterException error) { ctx.showError(error); }
        });
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private static void addRow(JPanel panel, int row, String label, java.awt.Component field) {
        GridBagConstraints left = new GridBagConstraints();
        left.gridx = 0; left.gridy = row; left.anchor = GridBagConstraints.LINE_START;
        left.insets = new Insets(4, 2, 4, 10);
        JLabel lbl = new JLabel(label);
        lbl.setForeground(Color.DARK_GRAY);
        panel.add(lbl, left);
        GridBagConstraints right = new GridBagConstraints();
        right.gridx = 1; right.gridy = row; right.weightx = 1; right.fill = GridBagConstraints.HORIZONTAL;
        right.insets = new Insets(3, 0, 3, 2);
        panel.add(field, right);
    }
}
