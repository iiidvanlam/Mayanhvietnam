package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

/** Màn hình quản lý (Admin) / tra cứu (Nhân viên) kho Máy cũ theo từng chiếc & chi nhánh (bảng MySQL used_units). */
final class UsedUnitsPanel extends FeaturePanel {
    private record ProductChoice(Product product) {
        @Override public String toString() {
            return product == null ? "" : product.name + " [" + product.sku + "]";
        }
    }

    private record BranchChoice(Branch branch) {
        @Override public String toString() {
            return branch == null ? "Tất cả chi nhánh" : branch.name + " (" + branch.city + ")";
        }
    }

    private static final String[] STATUS_FILTERS = {"Tất cả trạng thái", "Còn sẵn để bán", "Đã bán / Đã ẩn"};

    private final Ui.ListTableModel<UsedUnit> model = new Ui.ListTableModel<>(List.of(
            new Ui.Column<UsedUnit>("Ảnh", String.class, u -> u.product == null ? "" : u.product.thumbnailUrl),
            new Ui.Column<UsedUnit>("Sản phẩm", String.class, UsedUnit::productName),
            new Ui.Column<UsedUnit>("Chi nhánh", String.class, UsedUnit::branchName),
            new Ui.Column<UsedUnit>("Phân hạng", String.class, u -> u.conditionGrade),
            new Ui.Column<UsedUnit>("Serial", String.class, u -> u.serialNumber),
            new Ui.Column<UsedUnit>("Shutter / Ghi chú", String.class, u -> u.shutterCount.isBlank() ? u.notes : u.shutterCount),
            new Ui.Column<UsedUnit>("Giá máy cũ", Ui.Money.class, u -> new Ui.Money(u.price)),
            new Ui.Column<UsedUnit>("BH", String.class, u -> u.warrantyMonths + "T"),
            new Ui.Column<UsedUnit>("Trạng thái", String.class, u -> u.isAvailable ? "Còn sẵn" : "Đã bán/Ẩn")));
    private final JTable table = new JTable(model);
    private final TableRowSorter<Ui.ListTableModel<UsedUnit>> sorter = new TableRowSorter<>(model);

    private final JTextField search = searchField("Tìm theo tên sản phẩm, serial, phân hạng hoặc chi nhánh");
    private final JComboBox<BranchChoice> branchFilter = new JComboBox<>();
    private final JComboBox<String> statusFilter = new JComboBox<>(STATUS_FILTERS);
    private final JLabel summary = new JLabel(" ");

    private List<Product> products = List.of();
    private List<Branch> branches = List.of();

    UsedUnitsPanel(AppContext ctx, boolean editable) {
        super(ctx,
                editable ? "Quản lý kho Máy cũ" : "Tra cứu kho Máy cũ",
                editable ? "Quản lý từng chiếc máy cũ theo phân hạng ngoại hình, số shot, serial và chi nhánh"
                        : "Kiểm tra máy cũ có sẵn tại các chi nhánh để tư vấn cho khách");
        if (editable) {
            JButton add = Ui.primary("+  Thêm máy cũ");
            add.addActionListener(e -> openEditor(null));
            addHeaderAction(add);
        }

        JPanel listPanel = Ui.card();
        JPanel toolbar = new JPanel(new BorderLayout(8, 6));
        toolbar.setOpaque(false);
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filters.setOpaque(false);
        filters.add(search);
        filters.add(branchFilter);
        filters.add(statusFilter);
        toolbar.add(filters, BorderLayout.NORTH);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton refresh = button("Làm mới");
        JButton export = button("Xuất CSV");
        actions.add(refresh);
        if (editable) {
            JButton edit = button("Sửa");
            JButton toggle = button("Đổi trạng thái bán");
            JButton delete = button("Xóa");
            edit.addActionListener(e -> {
                UsedUnit u = selected();
                if (u == null) { ctx.warn("Chọn máy cũ cần sửa trước."); return; }
                openEditor(u);
            });
            toggle.addActionListener(e -> toggleAvailability());
            delete.addActionListener(e -> deleteSelected());
            actions.add(edit);
            actions.add(toggle);
            actions.add(delete);
        }
        actions.add(export);
        toolbar.add(actions, BorderLayout.SOUTH);
        listPanel.add(toolbar, BorderLayout.NORTH);

        Ui.styleTable(table);
        table.setRowHeight(54);
        table.setRowSorter(sorter);
        sorter.setSortable(0, false);
        Ui.setWidths(table, 58, 220, 130, 115, 95, 160, 115, 48, 95);
        table.getColumnModel().getColumn(0).setCellRenderer(Ui.thumbRenderer(44));
        table.getColumnModel().getColumn(8).setCellRenderer(new AvailabilityRenderer());
        listPanel.add(new JScrollPane(table), BorderLayout.CENTER);
        summary.setForeground(Ui.MUTED);
        listPanel.add(summary, BorderLayout.SOUTH);
        add(listPanel, BorderLayout.CENTER);

        sorter.setRowFilter(new UsedFilter());
        onTextChange(search, this::applyFilters);
        branchFilter.addActionListener(e -> applyFilters());
        statusFilter.addActionListener(e -> applyFilters());
        refresh.addActionListener(e -> reload());
        export.addActionListener(e -> Ui.exportCsv(this, table, "may-cu"));
        if (editable) onDoubleClick(table, () -> { if (selected() != null) openEditor(selected()); });
    }

    @Override
    void reload() {
        ctx.runAsync("Đang tải kho máy cũ", () -> new Object[] {
                ctx.client().loadAllUsedUnits(),
                ctx.client().loadProducts(),
                ctx.client().loadBranches()
        }, result -> {
            @SuppressWarnings("unchecked") List<UsedUnit> units = (List<UsedUnit>) result[0];
            @SuppressWarnings("unchecked") List<Product> loadedProducts = (List<Product>) result[1];
            @SuppressWarnings("unchecked") List<Branch> loadedBranches = (List<Branch>) result[2];
            products = loadedProducts;
            branches = loadedBranches;
            Object prev = branchFilter.getSelectedItem();
            branchFilter.removeAllItems();
            branchFilter.addItem(new BranchChoice(null));
            for (Branch b : branches) branchFilter.addItem(new BranchChoice(b));
            if (prev != null) {
                for (int i = 0; i < branchFilter.getItemCount(); i++) {
                    if (branchFilter.getItemAt(i).toString().equals(prev.toString())) branchFilter.setSelectedIndex(i);
                }
            }
            model.setRows(units);
            applyFilters();
            ctx.setStatus(units.size() + " máy cũ  ·  Cập nhật từ database");
        });
    }

    private void applyFilters() {
        sorter.allRowsChanged();
        int available = 0;
        long totalValue = 0;
        for (int i = 0; i < table.getRowCount(); i++) {
            UsedUnit u = model.get(table.convertRowIndexToModel(i));
            if (u.isAvailable) {
                available++;
                totalValue += u.price;
            }
        }
        summary.setText("Hiển thị " + table.getRowCount() + "/" + model.getRowCount() + " máy cũ  ·  "
                + available + " máy còn sẵn  ·  Tổng giá trị còn sẵn: " + Ui.money(totalValue));
    }

    private UsedUnit selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.get(table.convertRowIndexToModel(row));
    }

    private void openEditor(UsedUnit existing) {
        if (products.isEmpty() || branches.isEmpty()) {
            ctx.warn("Cần có ít nhất 1 sản phẩm và 1 chi nhánh trong database.");
            return;
        }
        UsedUnit u = existing == null ? new UsedUnit() : existing;
        if (existing == null) {
            u.conditionGrade = "Like new";
            u.warrantyMonths = 6;
            u.testDays = 15;
            u.includedAccessories = "Pin zin, sạc zin, dây đeo, nắp body";
            u.isAvailable = true;
        }
        ProductChoice[] pChoices = products.stream().map(ProductChoice::new).toArray(ProductChoice[]::new);
        ProductChoice selP = pChoices[0];
        for (ProductChoice c : pChoices) if (c.product().id == u.productId) selP = c;

        BranchChoice[] bChoices = branches.stream().map(BranchChoice::new).toArray(BranchChoice[]::new);
        BranchChoice selB = bChoices[0];
        for (BranchChoice c : bChoices) if (c.branch().id == u.branchId) selB = c;

        FormDialog form = new FormDialog(this, existing == null ? "Thêm máy cũ vào kho" : "Cập nhật thông tin máy cũ")
                .combo("product", "Dòng sản phẩm", selP, pChoices)
                .combo("branch", "Chi nhánh lưu kho", selB, bChoices)
                .combo("grade", "Phân hạng ngoại hình", u.conditionGrade, Labels.USED_GRADES)
                .text("serial", "Số Serial", u.serialNumber)
                .text("shutter", "Số shot / Tình trạng kính", u.shutterCount)
                .number("price", "Giá bán máy cũ (VNĐ)", u.price)
                .number("warranty", "Bảo hành (tháng)", u.warrantyMonths)
                .number("testDays", "Bao test (ngày)", u.testDays)
                .text("acc", "Phụ kiện đi kèm", u.includedAccessories)
                .area("notes", "Ghi chú thêm", u.notes)
                .check("available", "Còn sẵn để bán", u.isAvailable)
                .rules(f -> {
                    if (!f.isNumber("price") || f.number("price") <= 0) return "Giá bán máy cũ phải là số dương.";
                    if (!f.isNumber("warranty") || !f.isNumber("testDays")) return "Bảo hành và ngày bao test phải là số không âm.";
                    return null;
                });
        if (!form.open()) return;
        UsedUnit result = new UsedUnit();
        result.id = u.id;
        result.productId = ((ProductChoice) form.selected("product")).product().id;
        result.branchId = ((BranchChoice) form.selected("branch")).branch().id;
        result.conditionGrade = (String) form.selected("grade");
        result.serialNumber = form.text("serial");
        result.shutterCount = form.text("shutter");
        result.price = form.number("price");
        result.warrantyMonths = (int) form.number("warranty");
        result.testDays = (int) form.number("testDays");
        result.includedAccessories = form.text("acc");
        result.notes = form.text("notes");
        result.isAvailable = form.checked("available");
        ctx.runAsync("Đang lưu máy cũ", () -> { ctx.client().saveUsedUnit(result); return null; }, ignored -> {
            ctx.dataChanged();
            reload();
        });
    }

    private void toggleAvailability() {
        UsedUnit u = selected();
        if (u == null) { ctx.warn("Chọn máy cũ trước."); return; }
        boolean next = !u.isAvailable;
        ctx.runAsync("Đang cập nhật trạng thái máy cũ", () -> {
            ctx.client().toggleUsedUnitAvailable(u.id, next);
            return null;
        }, ignored -> {
            ctx.dataChanged();
            reload();
        });
    }

    private void deleteSelected() {
        UsedUnit u = selected();
        if (u == null) { ctx.warn("Chọn máy cũ cần xóa trước."); return; }
        if (!confirm("Xóa chiếc máy cũ \"" + u.productName() + " (" + u.conditionGrade + ")\" khỏi kho?")) return;
        ctx.runAsync("Đang xóa máy cũ", () -> { ctx.client().deleteUsedUnit(u.id); return null; }, ignored -> {
            ctx.dataChanged();
            reload();
        });
    }

    private final class UsedFilter extends RowFilter<Ui.ListTableModel<UsedUnit>, Integer> {
        @Override
        public boolean include(Entry<? extends Ui.ListTableModel<UsedUnit>, ? extends Integer> entry) {
            UsedUnit u = entry.getModel().get(entry.getIdentifier());
            BranchChoice bc = (BranchChoice) branchFilter.getSelectedItem();
            if (bc != null && bc.branch() != null && u.branchId != bc.branch().id) return false;
            int statusIdx = statusFilter.getSelectedIndex();
            if (statusIdx == 1 && !u.isAvailable) return false;
            if (statusIdx == 2 && u.isAvailable) return false;
            String q = search.getText().trim().toLowerCase(Locale.ROOT);
            if (q.isEmpty()) return true;
            return (u.productName() + " " + u.branchName() + " " + u.conditionGrade + " " + u.serialNumber + " " + u.shutterCount + " " + u.notes)
                    .toLowerCase(Locale.ROOT).contains(q);
        }
    }

    private static final class AvailabilityRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, selected, focus, row, column);
            boolean avail = "Còn sẵn".equals(String.valueOf(value));
            if (!selected) c.setForeground(avail ? Ui.GREEN : Ui.MUTED);
            setFont(getFont().deriveFont(Font.BOLD));
            setBorder(Ui.CELL_PADDING);
            return c;
        }
    }
}
