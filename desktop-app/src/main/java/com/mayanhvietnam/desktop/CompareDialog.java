package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

/** Hộp thoại so sánh song song tối đa 3 sản phẩm (giá, tiền cọc, bảo hành và toàn bộ thông số kỹ thuật). */
final class CompareDialog extends JDialog {
    private final AppContext ctx;
    private final JPanel body = new JPanel(new BorderLayout(0, 14));
    private List<Product> products = List.of();

    CompareDialog(Component owner, AppContext ctx) {
        super(SwingUtilities.getWindowAncestor(owner), "So sánh sản phẩm", ModalityType.APPLICATION_MODAL);
        this.ctx = ctx;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(1020, 700);
        setMinimumSize(new Dimension(840, 560));
        setLocationRelativeTo(owner);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Ui.PAGE);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel title = new JLabel("So sánh sản phẩm (tối đa " + StoreState.MAX_COMPARE + " sản phẩm)");
        title.setForeground(Ui.INK);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));
        JButton clearAll = new JButton("Xóa tất cả so sánh");
        clearAll.setFocusPainted(false);
        clearAll.addActionListener(e -> {
            ctx.store().clearCompare();
            ctx.refreshCompareBadge();
            products = List.of();
            render();
        });
        header.add(title, BorderLayout.WEST);
        header.add(clearAll, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);

        body.setOpaque(false);
        root.add(body, BorderLayout.CENTER);

        JButton close = Ui.primary("Đóng");
        close.addActionListener(e -> dispose());
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        footer.setOpaque(false);
        footer.add(close);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
        loadComparedProducts();
    }

    private void loadComparedProducts() {
        List<Long> ids = ctx.store().compareIds();
        if (ids.isEmpty()) {
            products = List.of();
            render();
            return;
        }
        ctx.runAsync("Đang tải dữ liệu so sánh", () -> ctx.client().loadActiveProducts(), all -> {
            Map<Long, Product> byId = new HashMap<>();
            for (Product p : all) byId.put(p.id, p);
            List<Product> ordered = new ArrayList<>();
            for (Long id : ids) {
                Product p = byId.get(id);
                if (p != null) ordered.add(p);
            }
            products = ordered;
            render();
        });
    }

    private void render() {
        body.removeAll();
        if (products.isEmpty()) {
            JPanel emptyCard = Ui.card();
            JLabel msg = new JLabel("Chưa có sản phẩm nào trong danh sách so sánh. Hãy bấm nút \"SS\" trên thẻ sản phẩm để thêm (tối đa 3 sản phẩm).", SwingConstants.CENTER);
            msg.setForeground(Ui.MUTED);
            emptyCard.add(msg, BorderLayout.CENTER);
            body.add(emptyCard, BorderLayout.CENTER);
        } else {
            // Hàng thẻ ảnh + tên ở trên
            JPanel cardsRow = new JPanel(new GridLayout(1, products.size(), 14, 0));
            cardsRow.setOpaque(false);
            for (Product p : products) {
                JPanel card = Ui.card();
                card.setLayout(new BorderLayout(0, 8));
                ImageStore.ImageBox img = new ImageStore.ImageBox(160, 120);
                img.setUrl(p.thumbnailUrl);
                JPanel info = new JPanel();
                info.setOpaque(false);
                info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
                JLabel name = new JLabel("<html><body style='width:220px'>" + ProductCardFactory.escapeHtml(p.name) + "</body></html>");
                name.setFont(name.getFont().deriveFont(Font.BOLD, 13f));
                name.setForeground(Ui.INK);
                JLabel price = new JLabel(Ui.money(p.effectivePrice()));
                price.setForeground(Ui.ORANGE);
                price.setFont(price.getFont().deriveFont(Font.BOLD, 15f));
                info.add(name);
                info.add(Box.createVerticalStrut(4));
                info.add(price);

                JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
                btns.setOpaque(false);
                JButton remove = new JButton("Bỏ so sánh");
                remove.setFocusPainted(false);
                remove.addActionListener(e -> {
                    ctx.store().removeCompare(p.id);
                    ctx.refreshCompareBadge();
                    products = products.stream().filter(item -> item.id != p.id).toList();
                    render();
                });
                btns.add(remove);

                card.add(img, BorderLayout.NORTH);
                card.add(info, BorderLayout.CENTER);
                card.add(btns, BorderLayout.SOUTH);
                cardsRow.add(card);
            }
            body.add(cardsRow, BorderLayout.NORTH);

            // Bảng ma trận so sánh thông số
            List<String[]> rows = buildRows();
            CompareTableModel model = new CompareTableModel(products, rows);
            JTable table = new JTable(model);
            Ui.styleTable(table);
            table.setRowHeight(34);
            table.getColumnModel().getColumn(0).setPreferredWidth(180);
            table.setDefaultRenderer(Object.class, new DiffRenderer(rows));
            JPanel tableCard = Ui.card();
            tableCard.add(Ui.sectionTitle("So sánh chi tiết thông số & chính sách (dòng có sự khác biệt được tô nhẹ)"), BorderLayout.NORTH);
            tableCard.add(new JScrollPane(table), BorderLayout.CENTER);
            body.add(tableCard, BorderLayout.CENTER);
        }
        body.revalidate();
        body.repaint();
    }

    private List<String[]> buildRows() {
        List<String[]> rows = new ArrayList<>();
        rows.add(row("Giá chính hãng", p -> Ui.money(p.effectivePrice())));
        rows.add(row("Giá nhập khẩu", p -> p.hasImportPrice() ? Ui.money(p.effectiveImportPrice()) : "—"));
        rows.add(row("Tiền cọc quy định", p -> Ui.money(CartPanel.calculateDeposit(p.effectivePrice()))));
        rows.add(row("Thương hiệu", Product::brandName));
        rows.add(row("Danh mục", Product::categoryName));
        rows.add(row("Phân loại", p -> p.subType == null || p.subType.isBlank() ? Labels.productType(p.productType) : Labels.subType(p.subType)));
        rows.add(row("Bảo hành", p -> p.warrantyMonths + " tháng"));
        rows.add(row("Tồn kho hàng mới", p -> p.stockQuantity > 0 ? "Còn " + p.stockQuantity : "Hết hàng"));
        rows.add(row("Máy cũ có sẵn", p -> p.usedCount > 0 ? p.usedCount + " máy (từ " + Ui.money(p.minUsedPrice) + ")" : "Không có"));
        rows.add(row("Quà tặng kèm", p -> p.promoGifts != null && !p.promoGifts.isEmpty() ? String.join("; ", p.promoGifts) : "—"));

        Set<String> specKeys = new LinkedHashSet<>();
        for (Product p : products) {
            if (p.specsJson != null) specKeys.addAll(p.specsJson.keySet());
        }
        for (String key : specKeys) {
            rows.add(row(key, p -> {
                if (p.specsJson == null) return "—";
                String val = p.specsJson.get(key);
                return val == null || val.isBlank() ? "—" : val;
            }));
        }
        return rows;
    }

    private String[] row(String label, java.util.function.Function<Product, String> getter) {
        String[] cells = new String[products.size() + 1];
        cells[0] = label;
        for (int i = 0; i < products.size(); i++) cells[i + 1] = getter.apply(products.get(i));
        return cells;
    }

    private static final class CompareTableModel extends AbstractTableModel {
        private final List<Product> products;
        private final List<String[]> rows;

        CompareTableModel(List<Product> products, List<String[]> rows) {
            this.products = products;
            this.rows = rows;
        }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return products.size() + 1; }
        @Override public String getColumnName(int col) {
            if (col == 0) return "Tiêu chí";
            String name = products.get(col - 1).name;
            return name.length() > 36 ? name.substring(0, 34) + "…" : name;
        }
        @Override public Object getValueAt(int row, int col) { return rows.get(row)[col]; }
    }

    private static final class DiffRenderer extends DefaultTableCellRenderer {
        private static final Color DIFF_BG = new Color(255, 249, 240);
        private final List<String[]> rows;

        DiffRenderer(List<String[]> rows) { this.rows = rows; }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, focus, row, column);
            setBorder(Ui.CELL_PADDING);
            String text = value == null ? "" : String.valueOf(value);
            setToolTipText(text.length() > 35 ? text : null);
            if (!selected) {
                boolean different = isRowDifferent(rows.get(row));
                setBackground(different && column > 0 ? DIFF_BG : Color.WHITE);
                setForeground(column == 0 ? Ui.INK : Ui.INK);
            }
            setFont(getFont().deriveFont(column == 0 ? Font.BOLD : Font.PLAIN));
            return this;
        }

        private static boolean isRowDifferent(String[] row) {
            if (row.length <= 2) return false;
            String first = row[1];
            for (int i = 2; i < row.length; i++) {
                if (!first.equals(row[i])) return true;
            }
            return false;
        }
    }
}
