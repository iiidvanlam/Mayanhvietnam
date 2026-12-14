package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.ArrayList;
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

/** Màn hình quản lý sản phẩm: tìm kiếm, lọc, thêm, sửa, xóa, cảnh báo tồn kho và xuất CSV. */
final class ProductPanel extends FeaturePanel {
    static final int LOW_STOCK = 3;
    private static final Category ALL_CATEGORIES = new Category(-1, "Tất cả danh mục");
    private static final Brand ALL_BRANDS = new Brand(-1, "Tất cả thương hiệu");
    private static final String[] STOCK_FILTERS = {"Mọi tồn kho", "Sắp hết hàng (≤ " + LOW_STOCK + ")", "Hết hàng", "Đang bán", "Đã ẩn"};

    private final Ui.ListTableModel<Product> model = new Ui.ListTableModel<>(List.of(
            new Ui.Column<Product>("Ảnh", String.class, p -> p.thumbnailUrl),
            new Ui.Column<Product>("SKU", String.class, p -> p.sku),
            new Ui.Column<Product>("Sản phẩm", String.class, p -> p.name),
            new Ui.Column<Product>("Thương hiệu", String.class, Product::brandName),
            new Ui.Column<Product>("Danh mục", String.class, Product::categoryName),
            new Ui.Column<Product>("Giá niêm yết", Ui.Money.class, p -> new Ui.Money(p.officialPrice)),
            new Ui.Column<Product>("Tồn kho", Integer.class, p -> p.stockQuantity),
            new Ui.Column<Product>("Trạng thái", String.class, p -> p.active ? "Đang bán" : "Đã ẩn")));
    private final JTable table = new JTable(model);
    private final TableRowSorter<Ui.ListTableModel<Product>> sorter = new TableRowSorter<>(model);
    private final JTextField search = searchField("Tìm theo tên sản phẩm, SKU, hãng hoặc danh mục");
    private final JComboBox<Category> categoryFilter = new JComboBox<>();
    private final JComboBox<Brand> brandFilter = new JComboBox<>();
    private final JComboBox<String> stockFilter = new JComboBox<>(STOCK_FILTERS);
    private final JLabel summary = new JLabel(" ");
    private List<Category> categories = List.of();
    private List<Brand> brands = List.of();

    ProductPanel(AppContext ctx) {
        this(ctx, true);
    }

    ProductPanel(AppContext ctx, boolean editable) {
        super(ctx, editable ? "Quản lý sản phẩm" : "Tra cứu kho sản phẩm",
                editable ? "Danh mục hàng hóa, giá bán và tồn kho của cửa hàng" : "Kiểm tra giá niêm yết, tồn kho và cảnh báo sắp hết hàng");
        JButton add = editable ? Ui.primary("+  Thêm sản phẩm") : null;
        if (add != null) addHeaderAction(add);

        JPanel listPanel = Ui.card();
        JPanel toolbar = new JPanel(new BorderLayout(0, 8));
        toolbar.setOpaque(false);
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filters.setOpaque(false);
        filters.add(search);
        filters.add(categoryFilter);
        filters.add(brandFilter);
        filters.add(stockFilter);
        toolbar.add(filters, BorderLayout.NORTH);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton refresh = button("Làm mới");
        JButton export = button("Xuất CSV");
        actions.add(refresh);
        if (editable) {
            JButton edit = button("Sửa");
            JButton delete = button("Xóa");
            edit.addActionListener(event -> {
                Product selected = selected();
                if (selected == null) { ctx.warn("Chọn sản phẩm cần sửa trước."); return; }
                openDialog(selected);
            });
            delete.addActionListener(event -> deleteSelected());
            actions.add(edit);
            actions.add(delete);
        }
        actions.add(export);
        toolbar.add(actions, BorderLayout.SOUTH);
        listPanel.add(toolbar, BorderLayout.NORTH);

        Ui.styleTable(table);
        table.setRowHeight(56);
        table.setRowSorter(sorter);
        sorter.setSortable(0, false);
        Ui.setWidths(table, 60, 100, 270, 110, 140, 125, 76, 86);
        table.getColumnModel().getColumn(0).setCellRenderer(Ui.thumbRenderer(46));
        table.getColumnModel().getColumn(6).setCellRenderer(new StockRenderer());
        listPanel.add(new JScrollPane(table), BorderLayout.CENTER);
        summary.setForeground(Ui.MUTED);
        listPanel.add(summary, BorderLayout.SOUTH);
        add(listPanel, BorderLayout.CENTER);

        sorter.setRowFilter(new ProductFilter());
        onTextChange(search, this::applyFilters);
        categoryFilter.addActionListener(event -> applyFilters());
        brandFilter.addActionListener(event -> applyFilters());
        stockFilter.addActionListener(event -> applyFilters());
        if (add != null) add.addActionListener(event -> openDialog(null));
        refresh.addActionListener(event -> reload());
        export.addActionListener(event -> Ui.exportCsv(this, table, "san-pham"));
        if (editable) onDoubleClick(table, () -> openDialog(selected()));
    }

    /** Cho phép màn Tổng quan mở thẳng danh sách sản phẩm sắp hết hàng. */
    void showLowStock() {
        stockFilter.setSelectedIndex(1);
    }

    @Override
    void reload() {
        ctx.runAsync("Đang tải sản phẩm", () -> new Object[] {
                ctx.client().loadCategories(), ctx.client().loadBrands(), ctx.client().loadProducts()
        }, result -> {
            @SuppressWarnings("unchecked") List<Category> loadedCategories = (List<Category>) result[0];
            @SuppressWarnings("unchecked") List<Brand> loadedBrands = (List<Brand>) result[1];
            @SuppressWarnings("unchecked") List<Product> products = (List<Product>) result[2];
            categories = loadedCategories;
            brands = loadedBrands;
            refillCombo(categoryFilter, ALL_CATEGORIES, categories);
            refillCombo(brandFilter, ALL_BRANDS, brands);
            model.setRows(products);
            applyFilters();
            ctx.setStatus(products.size() + " sản phẩm  ·  Cập nhật từ database");
        });
    }

    private static <T> void refillCombo(JComboBox<T> combo, T all, List<T> items) {
        Object previous = combo.getSelectedItem();
        combo.removeAllItems();
        combo.addItem(all);
        for (T item : items) combo.addItem(item);
        if (previous != null) {
            for (int i = 0; i < combo.getItemCount(); i++) {
                if (combo.getItemAt(i).toString().equals(previous.toString())) combo.setSelectedIndex(i);
            }
        }
    }

    private void applyFilters() {
        sorter.allRowsChanged();
        long stockValue = 0;
        int lowStock = 0;
        for (int i = 0; i < table.getRowCount(); i++) {
            Product p = model.get(table.convertRowIndexToModel(i));
            stockValue += p.officialPrice * (long) p.stockQuantity;
            if (p.stockQuantity <= LOW_STOCK) lowStock++;
        }
        summary.setText("Hiển thị " + table.getRowCount() + "/" + model.getRowCount() + " sản phẩm  ·  "
                + lowStock + " sản phẩm sắp hết hàng  ·  Giá trị tồn kho (theo giá niêm yết): " + Ui.money(stockValue));
    }

    private void openDialog(Product selected) {
        List<Category> activeCategories = new ArrayList<>();
        for (Category c : categories) if (c.isActive || (selected != null && c.id == selected.categoryId)) activeCategories.add(c);
        List<Brand> activeBrands = new ArrayList<>();
        for (Brand b : brands) if (b.isActive || (selected != null && b.id == selected.brandId)) activeBrands.add(b);
        if (activeCategories.isEmpty() || activeBrands.isEmpty()) {
            ctx.warn("Database chưa có danh mục hoặc thương hiệu đang hoạt động.");
            return;
        }
        ProductDialog dialog = new ProductDialog(this, ctx, selected, activeCategories, activeBrands);
        dialog.setVisible(true);
        if (!dialog.isSaved()) return;
        ctx.runAsync("Đang lưu sản phẩm", () -> { ctx.client().saveProduct(dialog.getProduct()); return null; }, ignored -> {
            ctx.dataChanged();
            reload();
        });
    }

    private void deleteSelected() {
        Product selected = selected();
        if (selected == null) { ctx.warn("Chọn sản phẩm cần xóa trước."); return; }
        if (!confirm("Xóa sản phẩm \"" + selected.name + "\" khỏi database?")) return;
        ctx.runAsync("Đang xóa sản phẩm", () -> { ctx.client().deleteProduct(selected.id); return null; }, ignored -> {
            ctx.dataChanged();
            reload();
        });
    }

    private Product selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.get(table.convertRowIndexToModel(row));
    }

    /** Bộ lọc kết hợp: ô tìm kiếm + danh mục + thương hiệu + tình trạng tồn kho. */
    private final class ProductFilter extends RowFilter<Ui.ListTableModel<Product>, Integer> {
        @Override
        public boolean include(Entry<? extends Ui.ListTableModel<Product>, ? extends Integer> entry) {
            Product p = entry.getModel().get(entry.getIdentifier());
            String query = search.getText().trim().toLowerCase(Locale.ROOT);
            if (!query.isEmpty()) {
                String haystack = (p.sku + " " + p.name + " " + p.brandName() + " " + p.categoryName()).toLowerCase(Locale.ROOT);
                if (!haystack.contains(query)) return false;
            }
            Category category = (Category) categoryFilter.getSelectedItem();
            if (category != null && category.id >= 0 && p.categoryId != category.id) return false;
            Brand brand = (Brand) brandFilter.getSelectedItem();
            if (brand != null && brand.id >= 0 && p.brandId != brand.id) return false;
            return switch (stockFilter.getSelectedIndex()) {
                case 1 -> p.stockQuantity <= LOW_STOCK;
                case 2 -> p.stockQuantity == 0;
                case 3 -> p.active;
                case 4 -> !p.active;
                default -> true;
            };
        }
    }

    /** Tô đỏ số lượng tồn kho thấp để nhân viên dễ nhận biết. */
    private static final class StockRenderer extends DefaultTableCellRenderer {
        StockRenderer() { setHorizontalAlignment(RIGHT); }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, selected, focus, row, column);
            int stock = value instanceof Integer number ? number : 0;
            if (!selected) c.setForeground(stock == 0 ? Ui.RED : stock <= LOW_STOCK ? new Color(200, 120, 20) : Ui.INK);
            setFont(getFont().deriveFont(stock <= LOW_STOCK ? java.awt.Font.BOLD : java.awt.Font.PLAIN));
            setBorder(Ui.CELL_PADDING);
            return c;
        }
    }
}
