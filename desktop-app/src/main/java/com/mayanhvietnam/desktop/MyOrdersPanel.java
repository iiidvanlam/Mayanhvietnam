package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.print.PrinterException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.table.TableRowSorter;

/** Màn hình lịch sử đơn hàng của chính Người dùng đang đăng nhập. */
final class MyOrdersPanel extends FeaturePanel {
    private static final String ALL = "Tất cả trạng thái";

    private final Ui.ListTableModel<Order> model = new Ui.ListTableModel<>(List.of(
            new Ui.Column<Order>("Mã đơn", String.class, o -> o.orderCode),
            new Ui.Column<Order>("Ngày đặt", Ui.DateTime.class, o -> Ui.DateTime.of(o.createdAt)),
            new Ui.Column<Order>("Thanh toán", String.class, o -> Labels.paymentMethod(o.paymentMethod)),
            new Ui.Column<Order>("Tổng tiền", Ui.Money.class, o -> new Ui.Money(o.totalAmount)),
            new Ui.Column<Order>("Tiền cọc", Ui.Money.class, o -> new Ui.Money(o.depositAmount)),
            new Ui.Column<Order>("TT cọc", String.class, o -> Labels.paymentStatus(o.paymentStatus)),
            new Ui.Column<Order>("Trạng thái", String.class, o -> Labels.orderStatus(o.status))));
    private final JTable table = new JTable(model);
    private final TableRowSorter<Ui.ListTableModel<Order>> sorter = new TableRowSorter<>(model);

    private final Ui.ListTableModel<OrderItem> itemModel = new Ui.ListTableModel<>(List.of(
            new Ui.Column<OrderItem>("Sản phẩm", String.class, i -> i.productNameSnapshot),
            new Ui.Column<OrderItem>("Phân loại", String.class, i -> i.conditionLabel),
            new Ui.Column<OrderItem>("Đơn giá", Ui.Money.class, i -> new Ui.Money(i.unitPrice)),
            new Ui.Column<OrderItem>("SL", Integer.class, i -> i.quantity),
            new Ui.Column<OrderItem>("Thành tiền", Ui.Money.class, i -> new Ui.Money(i.lineTotal))));
    private final JTable itemTable = new JTable(itemModel);

    private final JTextField search = searchField("Tìm theo mã đơn hàng");
    private final JComboBox<String> statusFilter = new JComboBox<>();
    private final JLabel summary = new JLabel(" ");
    private final JTextArea detail = new JTextArea();
    private final JButton payQr = Ui.primary("Thanh toán cọc QR");
    private final JButton cancelOrder = button("Hủy đơn hàng");
    private final JButton print = button("Xem / In hóa đơn");
    private long itemsLoadedFor = -1;

    MyOrdersPanel(AppContext ctx) {
        super(ctx, "Đơn hàng của tôi", "Theo dõi trạng thái đơn hàng, tiền cọc và chi tiết hóa đơn đã đặt");
        JButton refresh = button("Làm mới");
        addHeaderAction(refresh);

        statusFilter.addItem(ALL);
        for (String label : Labels.ORDER_STATUS.values()) statusFilter.addItem(label);

        JPanel listPanel = Ui.card();
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toolbar.setOpaque(false);
        toolbar.add(search);
        toolbar.add(statusFilter);
        listPanel.add(toolbar, BorderLayout.NORTH);
        Ui.styleTable(table);
        table.setRowSorter(sorter);
        Ui.setWidths(table, 175, 130, 135, 115, 105, 140, 115);
        table.getColumnModel().getColumn(6).setCellRenderer(new OrderPanel.StatusRenderer());
        listPanel.add(new JScrollPane(table), BorderLayout.CENTER);
        summary.setForeground(Ui.MUTED);
        listPanel.add(summary, BorderLayout.SOUTH);

        JPanel detailPanel = Ui.card();
        JPanel detailHeader = new JPanel(new BorderLayout());
        detailHeader.setOpaque(false);
        detailHeader.add(Ui.sectionTitle("Chi tiết đơn hàng"), BorderLayout.WEST);
        JPanel detailActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        detailActions.setOpaque(false);
        detailActions.add(payQr);
        detailActions.add(cancelOrder);
        detailActions.add(print);
        detailHeader.add(detailActions, BorderLayout.EAST);
        detailPanel.add(detailHeader, BorderLayout.NORTH);
        detail.setEditable(false);
        detail.setLineWrap(true);
        detail.setWrapStyleWord(true);
        detail.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        detail.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        Ui.styleTable(itemTable);
        Ui.setWidths(itemTable, 160, 130, 118, 42, 120);
        JPanel detailBody = new JPanel(new GridLayout(1, 2, 14, 0));
        detailBody.setOpaque(false);
        detailBody.add(new JScrollPane(detail));
        detailBody.add(new JScrollPane(itemTable));
        detailPanel.add(detailBody, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, listPanel, detailPanel);
        split.setResizeWeight(0.55);
        split.setBorder(null);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);

        sorter.setRowFilter(new MyOrderFilter());
        onTextChange(search, this::applyFilters);
        statusFilter.addActionListener(event -> applyFilters());
        refresh.addActionListener(event -> reload());
        payQr.addActionListener(event -> openQrDeposit());
        cancelOrder.addActionListener(event -> cancelSelectedOrder());
        print.addActionListener(event -> printInvoice());
        table.getSelectionModel().addListSelectionListener(event -> { if (!event.getValueIsAdjusting()) showSelected(); });
        showSelected();
    }

    @Override
    void reload() {
        ctx.runAsync("Đang tải đơn hàng của bạn", () -> ctx.client().loadMyOrders(), orders -> {
            model.setRows(orders);
            itemsLoadedFor = -1;
            applyFilters();
            showSelected();
            ctx.setStatus("Bạn có " + orders.size() + " đơn hàng");
        });
    }

    private void applyFilters() {
        sorter.allRowsChanged();
        summary.setText("Hiển thị " + table.getRowCount() + "/" + model.getRowCount() + " đơn hàng");
    }

    private Order selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.get(table.convertRowIndexToModel(row));
    }

    private void showSelected() {
        Order o = selected();
        boolean has = o != null;
        boolean unpaid = has && !"deposit_paid".equals(o.paymentStatus) && !"paid".equals(o.paymentStatus);
        boolean canQr = unpaid && !"cancelled".equals(o.status) && o.depositAmount > 0
                && ("BANK_TRANSFER".equals(o.paymentMethod) || "VNPAY".equals(o.paymentMethod));
        boolean canCancel = unpaid && "pending".equals(o.status);
        payQr.setEnabled(canQr);
        cancelOrder.setEnabled(canCancel);
        print.setEnabled(has);
        if (!has) {
            detail.setText("Chọn một đơn hàng ở trên để xem chi tiết sản phẩm và tình trạng thanh toán.");
            itemModel.setRows(List.of());
            itemsLoadedFor = -1;
            return;
        }
        detail.setText(describe(o));
        detail.setCaretPosition(0);
        if (itemsLoadedFor != o.id) {
            itemModel.setRows(List.of());
            long orderId = o.id;
            ctx.runAsync("Đang tải sản phẩm của đơn " + o.orderCode, () -> ctx.client().loadOrderItems(orderId), items -> {
                Order current = selected();
                if (current != null && current.id == orderId) {
                    itemModel.setRows(items);
                    itemsLoadedFor = orderId;
                }
            });
        }
    }

    private void openQrDeposit() {
        Order o = selected();
        if (o == null) return;
        DatabaseClient.OrderResult res = new DatabaseClient.OrderResult(
                o.id, o.orderCode, o.totalAmount, o.depositAmount, o.remainingAmount,
                o.paymentMethod, o.paymentStatus, o.status, o.paymentAccessToken);
        new OrderSuccessDialog(this, ctx, res, true).setVisible(true);
        reload();
    }

    private void cancelSelectedOrder() {
        Order o = selected();
        if (o == null) return;
        int confirm = javax.swing.JOptionPane.showConfirmDialog(
                this,
                "Bạn chắc chắn muốn hủy đơn hàng " + o.orderCode + "?\n(Hệ thống sẽ tự động hoàn lại tồn kho cho cửa hàng.)",
                "Xác nhận hủy đơn",
                javax.swing.JOptionPane.YES_NO_OPTION);
        if (confirm != javax.swing.JOptionPane.YES_OPTION) return;
        ctx.runAsync("Đang hủy đơn hàng " + o.orderCode, () -> {
            ctx.client().cancelMyOrder(o.id);
            return null;
        }, ignored -> {
            ctx.dataChanged();
            reload();
            ctx.info("Đã hủy đơn hàng " + o.orderCode + " thành công.");
        });
    }

    private static String describe(Order o) {
        StringBuilder text = new StringBuilder();
        text.append("Mã đơn: ").append(o.orderCode).append('\n');
        text.append("Ngày đặt: ").append(Ui.dateTime(o.createdAt)).append('\n');
        text.append("Người nhận: ").append(o.salutation).append(' ').append(o.customerName).append("  ·  ").append(o.customerPhone).append('\n');
        text.append("Địa chỉ giao: ").append(o.shippingAddress).append('\n');
        if (!o.note.isBlank()) text.append("Ghi chú: ").append(o.note).append('\n');
        text.append('\n');
        text.append("Phương thức: ").append(Labels.paymentMethod(o.paymentMethod)).append('\n');
        text.append("Tổng cộng: ").append(Ui.money(o.totalAmount)).append('\n');
        text.append("Tiền cọc: ").append(Ui.money(o.depositAmount)).append(" (").append(Labels.paymentStatus(o.paymentStatus)).append(")\n");
        text.append("Còn phải trả khi nhận: ").append(Ui.money(o.remainingAmount)).append('\n');
        text.append("Trạng thái: ").append(Labels.orderStatus(o.status));
        return text.toString();
    }

    private void printInvoice() {
        Order o = selected();
        if (o == null) return;
        if (itemsLoadedFor != o.id) {
            ctx.warn("Đang tải danh sách sản phẩm của đơn hàng, vui lòng thử lại sau giây lát.");
            return;
        }
        List<OrderItem> items = new ArrayList<>(itemModel.rows());
        StringBuilder text = new StringBuilder();
        text.append("            MÁY ẢNH VIỆT NAM\n");
        text.append("          HÓA ĐƠN ĐẶT HÀNG\n");
        text.append("==========================================\n");
        text.append(describe(o)).append("\n\n------------------------------------------\nSẢN PHẨM\n");
        for (OrderItem item : items) {
            text.append("- ").append(item.productNameSnapshot).append('\n');
            text.append("    ").append(item.quantity).append(" x ").append(Ui.money(item.unitPrice))
                    .append(" = ").append(Ui.money(item.lineTotal)).append('\n');
        }
        text.append("------------------------------------------\n");
        text.append("TỔNG CỘNG: ").append(Ui.money(o.totalAmount)).append('\n');

        JTextArea area = new JTextArea(text.toString(), 26, 46);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "Hóa đơn " + o.orderCode, JDialog.ModalityType.APPLICATION_MODAL);
        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(new JScrollPane(area), BorderLayout.CENTER);
        JButton printButton = Ui.primary("In");
        JButton close = new JButton("Đóng");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(close); buttons.add(printButton);
        content.add(buttons, BorderLayout.SOUTH);
        close.addActionListener(event -> dialog.dispose());
        printButton.addActionListener(event -> {
            try { area.print(); } catch (PrinterException error) { ctx.showError(error); }
        });
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private final class MyOrderFilter extends RowFilter<Ui.ListTableModel<Order>, Integer> {
        @Override
        public boolean include(Entry<? extends Ui.ListTableModel<Order>, ? extends Integer> entry) {
            Order o = entry.getModel().get(entry.getIdentifier());
            String status = (String) statusFilter.getSelectedItem();
            if (status != null && !ALL.equals(status) && !status.equals(Labels.orderStatus(o.status))) return false;
            String query = search.getText().trim().toLowerCase(Locale.ROOT);
            return query.isEmpty() || o.orderCode.toLowerCase(Locale.ROOT).contains(query);
        }
    }
}
