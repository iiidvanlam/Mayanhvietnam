package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.print.PrinterException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

/** Màn hình quản lý đơn hàng: xem chi tiết, cập nhật trạng thái, xác nhận tiền cọc, in hóa đơn. */
final class OrderPanel extends FeaturePanel {
    private static final String ALL = "Tất cả trạng thái";

    private final Ui.ListTableModel<Order> model = new Ui.ListTableModel<>(List.of(
            new Ui.Column<Order>("Mã đơn", String.class, o -> o.orderCode),
            new Ui.Column<Order>("Ngày đặt", Ui.DateTime.class, o -> Ui.DateTime.of(o.createdAt)),
            new Ui.Column<Order>("Khách hàng", String.class, o -> o.customerName),
            new Ui.Column<Order>("Điện thoại", String.class, o -> o.customerPhone),
            new Ui.Column<Order>("Thanh toán", String.class, o -> Labels.paymentMethod(o.paymentMethod)),
            new Ui.Column<Order>("Tổng tiền", Ui.Money.class, o -> new Ui.Money(o.totalAmount)),
            new Ui.Column<Order>("Tiền cọc", String.class, o -> Labels.paymentStatus(o.paymentStatus)),
            new Ui.Column<Order>("Trạng thái", String.class, o -> Labels.orderStatus(o.status))));
    private final JTable table = new JTable(model);
    private final TableRowSorter<Ui.ListTableModel<Order>> sorter = new TableRowSorter<>(model);
    private final Ui.ListTableModel<OrderItem> itemModel = new Ui.ListTableModel<>(List.of(
            new Ui.Column<OrderItem>("Sản phẩm", String.class, i -> i.productNameSnapshot),
            new Ui.Column<OrderItem>("Loại", String.class, i -> "used".equals(i.itemType) ? "Máy cũ" : "Hàng mới"),
            new Ui.Column<OrderItem>("Đơn giá", Ui.Money.class, i -> new Ui.Money(i.unitPrice)),
            new Ui.Column<OrderItem>("Giảm giá", Ui.Money.class, i -> new Ui.Money(i.discountAmount)),
            new Ui.Column<OrderItem>("SL", Integer.class, i -> i.quantity),
            new Ui.Column<OrderItem>("Thành tiền", Ui.Money.class, i -> new Ui.Money(i.lineTotal))));
    private final JTable itemTable = new JTable(itemModel);
    private final JTextField search = searchField("Tìm theo mã đơn, tên khách hoặc số điện thoại");
    private final JComboBox<String> statusFilter = new JComboBox<>();
    private final JLabel summary = new JLabel(" ");
    private final JTextArea detail = new JTextArea();
    private final JButton confirmOrder = button("Xác nhận đơn");
    private final JButton ship = button("Giao hàng");
    private final JButton complete = button("Hoàn tất");
    private final JButton cancel = button("Hủy đơn");
    private final JButton deposit = button("Xác nhận đã nhận cọc");
    private final JButton print = button("In hóa đơn");
    private long itemsLoadedFor = -1;

    OrderPanel(AppContext ctx) {
        super(ctx, "Quản lý đơn hàng", "Theo dõi đơn đặt hàng, tiền cọc và tiến trình giao hàng");
        JButton refresh = button("Làm mới");
        JButton export = button("Xuất CSV");
        addHeaderAction(refresh);
        addHeaderAction(export);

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
        Ui.setWidths(table, 172, 132, 142, 104, 130, 116, 115, 105);
        table.getColumnModel().getColumn(7).setCellRenderer(new StatusRenderer());
        listPanel.add(new JScrollPane(table), BorderLayout.CENTER);
        summary.setForeground(Ui.MUTED);
        listPanel.add(summary, BorderLayout.SOUTH);

        JPanel detailPanel = Ui.card();
        JPanel detailHeader = new JPanel(new BorderLayout());
        detailHeader.setOpaque(false);
        detailHeader.add(Ui.sectionTitle("Chi tiết đơn hàng"), BorderLayout.WEST);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        actions.add(confirmOrder); actions.add(ship); actions.add(complete); actions.add(cancel); actions.add(deposit); actions.add(print);
        detailHeader.add(actions, BorderLayout.EAST);
        detailPanel.add(detailHeader, BorderLayout.NORTH);
        detail.setEditable(false);
        detail.setLineWrap(true);
        detail.setWrapStyleWord(true);
        detail.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        detail.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        Ui.styleTable(itemTable);
        Ui.setWidths(itemTable, 155, 82, 115, 84, 40, 118);
        JPanel detailBody = new JPanel(new GridLayout(1, 2, 14, 0));
        detailBody.setOpaque(false);
        detailBody.add(new JScrollPane(detail));
        detailBody.add(new JScrollPane(itemTable));
        detailPanel.add(detailBody, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, listPanel, detailPanel);
        split.setResizeWeight(0.58);
        split.setBorder(null);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);

        sorter.setRowFilter(new OrderFilter());
        onTextChange(search, this::applyFilters);
        statusFilter.addActionListener(event -> applyFilters());
        refresh.addActionListener(event -> reload());
        export.addActionListener(event -> Ui.exportCsv(this, table, "don-hang"));
        table.getSelectionModel().addListSelectionListener(event -> { if (!event.getValueIsAdjusting()) showSelected(); });
        confirmOrder.addActionListener(event -> changeStatus("confirmed"));
        ship.addActionListener(event -> changeStatus("shipping"));
        complete.addActionListener(event -> changeStatus("completed"));
        cancel.addActionListener(event -> changeStatus("cancelled"));
        deposit.addActionListener(event -> confirmDeposit());
        print.addActionListener(event -> printInvoice());
        showSelected();
    }

    /** Cho phép màn Tổng quan mở thẳng danh sách đơn chờ xác nhận. */
    void showPending() {
        statusFilter.setSelectedItem(Labels.orderStatus("pending"));
    }

    @Override
    void reload() {
        String selectedCode = selected() == null ? null : selected().orderCode;
        ctx.runAsync("Đang tải đơn hàng", () -> ctx.client().loadOrders(), orders -> {
            model.setRows(orders);
            itemsLoadedFor = -1;
            applyFilters();
            if (selectedCode != null) {
                for (int i = 0; i < table.getRowCount(); i++) {
                    if (model.get(table.convertRowIndexToModel(i)).orderCode.equals(selectedCode)) {
                        table.setRowSelectionInterval(i, i);
                        break;
                    }
                }
            }
            showSelected();
            ctx.setStatus(orders.size() + " đơn hàng  ·  Cập nhật từ database");
        });
    }

    private void applyFilters() {
        sorter.allRowsChanged();
        long revenue = 0;
        for (int i = 0; i < table.getRowCount(); i++) {
            Order o = model.get(table.convertRowIndexToModel(i));
            if (o.countsAsRevenue()) revenue += o.totalAmount;
        }
        summary.setText("Hiển thị " + table.getRowCount() + "/" + model.getRowCount() + " đơn  ·  Doanh thu đã xác nhận cọc: " + Ui.money(revenue));
    }

    private Order selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.get(table.convertRowIndexToModel(row));
    }

    private void showSelected() {
        Order o = selected();
        boolean has = o != null;
        confirmOrder.setEnabled(has && "pending".equals(o.status));
        ship.setEnabled(has && "confirmed".equals(o.status));
        complete.setEnabled(has && "shipping".equals(o.status));
        cancel.setEnabled(has && !"completed".equals(o.status) && !"cancelled".equals(o.status));
        deposit.setEnabled(has && canConfirmDeposit(o));
        print.setEnabled(has);
        if (!has) {
            detail.setText("Chọn một đơn hàng trong danh sách để xem chi tiết.");
            itemModel.setRows(List.of());
            itemsLoadedFor = -1;
            return;
        }
        detail.setText(describe(o));
        detail.setCaretPosition(0);
        if (itemsLoadedFor != o.id) {
            itemModel.setRows(List.of());
            long orderId = o.id;
            ctx.runAsync("Đang tải chi tiết đơn " + o.orderCode, () -> ctx.client().loadOrderItems(orderId), items -> {
                Order current = selected();
                if (current != null && current.id == orderId) {
                    itemModel.setRows(items);
                    itemsLoadedFor = orderId;
                }
                ctx.setStatus("Đơn " + o.orderCode + " có " + items.size() + " sản phẩm");
            });
        }
    }

    private static boolean canConfirmDeposit(Order o) {
        return !"cancelled".equals(o.status) && o.depositAmount > 0 && !o.paymentReviewRequired
                && !List.of("deposit_paid", "paid", "refunded", "review_required").contains(o.paymentStatus);
    }

    private static String describe(Order o) {
        StringBuilder text = new StringBuilder();
        text.append("Mã đơn: ").append(o.orderCode).append('\n');
        text.append("Ngày đặt: ").append(Ui.dateTime(o.createdAt)).append('\n');
        text.append("Khách hàng: ").append(o.salutation).append(' ').append(o.customerName).append('\n');
        text.append("Điện thoại: ").append(o.customerPhone).append('\n');
        if (!o.customerEmail.isBlank()) text.append("Email: ").append(o.customerEmail).append('\n');
        text.append("Địa chỉ giao: ").append(o.shippingAddress).append('\n');
        if (!o.note.isBlank()) text.append("Ghi chú: ").append(o.note).append('\n');
        text.append('\n');
        text.append("Phương thức: ").append(Labels.paymentMethod(o.paymentMethod)).append('\n');
        text.append("Tạm tính: ").append(Ui.money(o.subtotal)).append('\n');
        text.append("Giảm giá: ").append(Ui.money(o.discountTotal)).append('\n');
        text.append("Tổng cộng: ").append(Ui.money(o.totalAmount)).append('\n');
        text.append("Tiền cọc: ").append(Ui.money(o.depositAmount)).append("  (").append(Labels.paymentStatus(o.paymentStatus)).append(")\n");
        text.append("Còn phải thu: ").append(Ui.money(o.remainingAmount)).append('\n');
        if (o.paidAt != null) text.append("Nhận cọc lúc: ").append(Ui.dateTime(o.paidAt)).append('\n');
        if (o.paymentReviewRequired) text.append("[!] Giao dịch cần đối soát thủ công\n");
        text.append("Trạng thái đơn: ").append(Labels.orderStatus(o.status));
        return text.toString();
    }

    private void changeStatus(String newStatus) {
        Order o = selected();
        if (o == null) return;
        String message = "cancelled".equals(newStatus)
                ? "Hủy đơn " + o.orderCode + "? Tồn kho sẽ được hoàn lại tự động và không thể khôi phục đơn đã hủy."
                : "Chuyển đơn " + o.orderCode + " sang trạng thái \"" + Labels.orderStatus(newStatus) + "\"?";
        if (!confirm(message)) return;
        ctx.runAsync("Đang cập nhật đơn hàng", () -> { ctx.client().updateOrderStatus(o.id, newStatus); return null; }, ignored -> {
            ctx.dataChanged();
            reload();
        });
    }

    private void confirmDeposit() {
        Order o = selected();
        if (o == null) return;
        if (!confirm("Xác nhận cửa hàng đã nhận " + Ui.money(o.depositAmount) + " tiền cọc cho đơn " + o.orderCode + "?")) return;
        ctx.runAsync("Đang xác nhận tiền cọc", () -> { ctx.client().confirmManualDeposit(o.orderCode); return null; }, ignored -> {
            ctx.dataChanged();
            reload();
        });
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
        text.append("          HÓA ĐƠN BÁN HÀNG\n");
        text.append("==========================================\n");
        text.append(describe(o)).append("\n\n");
        text.append("------------------------------------------\n");
        text.append("SẢN PHẨM\n");
        for (OrderItem item : items) {
            text.append("- ").append(item.productNameSnapshot).append('\n');
            text.append("    ").append(item.quantity).append(" x ").append(Ui.money(item.unitPrice));
            if (item.discountAmount > 0) text.append("  (giảm ").append(Ui.money(item.discountAmount)).append(')');
            text.append(" = ").append(Ui.money(item.lineTotal)).append('\n');
        }
        text.append("------------------------------------------\n");
        text.append("TỔNG CỘNG: ").append(Ui.money(o.totalAmount)).append('\n');
        text.append("\n        Cảm ơn quý khách đã mua hàng!\n");

        JTextArea area = new JTextArea(text.toString(), 30, 46);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "Hóa đơn " + o.orderCode, JDialog.ModalityType.APPLICATION_MODAL);
        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(new JScrollPane(area), BorderLayout.CENTER);
        JButton printButton = Ui.primary("In");
        JButton close = new JButton("Đóng");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(close);
        buttons.add(printButton);
        content.add(buttons, BorderLayout.SOUTH);
        close.addActionListener(event -> dialog.dispose());
        printButton.addActionListener(event -> {
            try {
                area.print();
            } catch (PrinterException error) {
                ctx.showError(error);
            }
        });
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private final class OrderFilter extends RowFilter<Ui.ListTableModel<Order>, Integer> {
        @Override
        public boolean include(Entry<? extends Ui.ListTableModel<Order>, ? extends Integer> entry) {
            Order o = entry.getModel().get(entry.getIdentifier());
            String status = (String) statusFilter.getSelectedItem();
            if (status != null && !ALL.equals(status) && !status.equals(Labels.orderStatus(o.status))) return false;
            String query = search.getText().trim().toLowerCase(Locale.ROOT);
            if (query.isEmpty()) return true;
            return (o.orderCode + " " + o.customerName + " " + o.customerPhone + " " + o.customerEmail).toLowerCase(Locale.ROOT).contains(query);
        }
    }

    /** Tô màu trạng thái đơn hàng. */
    static final class StatusRenderer extends DefaultTableCellRenderer {
        private static final Map<String, Color> COLORS = Map.of(
                "Chờ xác nhận", new Color(200, 120, 20),
                "Đã xác nhận", Ui.BLUE,
                "Đang giao", new Color(120, 70, 190),
                "Hoàn tất", Ui.GREEN,
                "Đã hủy", Ui.RED);

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, selected, focus, row, column);
            if (!selected) c.setForeground(COLORS.getOrDefault(String.valueOf(value), Ui.INK));
            setFont(getFont().deriveFont(Font.BOLD));
            setBorder(Ui.CELL_PADDING);
            return c;
        }
    }
}
