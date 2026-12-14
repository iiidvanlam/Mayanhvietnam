package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.TableRowSorter;

/** Danh sách hệ thống chi nhánh ở chế độ chỉ xem (dành cho Người dùng & Nhân viên). */
final class StoreBranchesPanel extends FeaturePanel {
    private final Ui.ListTableModel<Branch> model = new Ui.ListTableModel<>(List.of(
            new Ui.Column<Branch>("Tên chi nhánh", String.class, b -> b.name),
            new Ui.Column<Branch>("Thành phố", String.class, b -> b.city),
            new Ui.Column<Branch>("Địa chỉ", String.class, b -> b.address),
            new Ui.Column<Branch>("Điện thoại", String.class, b -> b.phone),
            new Ui.Column<Branch>("Zalo", String.class, b -> b.zaloPhone),
            new Ui.Column<Branch>("Giờ mở cửa", String.class, b -> b.openingHours)));
    private final JTable table = new JTable(model);
    private final TableRowSorter<Ui.ListTableModel<Branch>> sorter = new TableRowSorter<>(model);

    StoreBranchesPanel(AppContext ctx) {
        super(ctx, "Hệ thống chi nhánh", "Địa chỉ cửa hàng, hotline và giờ mở cửa của Máy Ảnh Việt Nam");
        JButton refresh = button("Làm mới");
        addHeaderAction(refresh);

        JPanel card = Ui.card();
        JTextField search = searchField("Tìm theo tên chi nhánh, thành phố hoặc địa chỉ");
        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setOpaque(false);
        toolbar.add(search, BorderLayout.WEST);
        card.add(toolbar, BorderLayout.NORTH);

        Ui.styleTable(table);
        table.setRowSorter(sorter);
        Ui.setWidths(table, 200, 110, 320, 110, 110, 220);
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        add(card, BorderLayout.CENTER);

        bindSearch(search, sorter, null);
        refresh.addActionListener(event -> reload());
    }

    @Override
    void reload() {
        ctx.runAsync("Đang tải chi nhánh", () -> ctx.client().loadBranches(), branches -> {
            List<Branch> active = branches.stream().filter(b -> b.isActive).toList();
            model.setRows(active);
            ctx.setStatus(active.size() + " chi nhánh đang hoạt động");
        });
    }
}
