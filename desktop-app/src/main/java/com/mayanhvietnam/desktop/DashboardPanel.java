package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;

/** Màn hình tổng quan: số liệu chính, biểu đồ doanh thu, sản phẩm bán chạy và đơn hàng mới. */
final class DashboardPanel extends FeaturePanel {
    private final JLabel revenue = new JLabel("-");
    private final JLabel totalOrders = new JLabel("-");
    private final JLabel pendingOrders = new JLabel("-");
    private final JLabel activeProducts = new JLabel("-");
    private final JLabel usedUnits = new JLabel("-");
    private final JLabel lowStock = new JLabel("-");
    private final BarChart chart = new BarChart();
    private final JComboBox<String> period = new JComboBox<>(new String[] {"6 tháng gần nhất", "12 tháng gần nhất"});
    private final Ui.ListTableModel<TopProduct> topModel = new Ui.ListTableModel<>(List.of(
            new Ui.Column<TopProduct>("#", Integer.class, TopProduct::rank),
            new Ui.Column<TopProduct>("Sản phẩm", String.class, TopProduct::name),
            new Ui.Column<TopProduct>("Đã bán", Integer.class, TopProduct::quantity),
            new Ui.Column<TopProduct>("Doanh số", Ui.Money.class, t -> new Ui.Money(t.amount()))));
    private final Ui.ListTableModel<Order> recentModel = new Ui.ListTableModel<>(List.of(
            new Ui.Column<Order>("Mã đơn", String.class, o -> o.orderCode),
            new Ui.Column<Order>("Ngày đặt", Ui.DateTime.class, o -> Ui.DateTime.of(o.createdAt)),
            new Ui.Column<Order>("Khách hàng", String.class, o -> o.customerName),
            new Ui.Column<Order>("Tổng tiền", Ui.Money.class, o -> new Ui.Money(o.totalAmount)),
            new Ui.Column<Order>("Tiền cọc", String.class, o -> Labels.paymentStatus(o.paymentStatus)),
            new Ui.Column<Order>("Trạng thái", String.class, o -> Labels.orderStatus(o.status))));
    private List<Order> orders = List.of();

    DashboardPanel(AppContext ctx, Runnable openPendingOrders, Runnable openLowStock) {
        super(ctx, "Tổng quan", "Tình hình kinh doanh của cửa hàng, số liệu lấy trực tiếp từ database");
        JButton refresh = button("Làm mới");
        refresh.addActionListener(event -> reload());
        addHeaderAction(refresh);

        JPanel body = new JPanel(new BorderLayout(0, 16));
        body.setOpaque(false);

        JPanel stats = new JPanel(new GridLayout(1, 6, 12, 0));
        stats.setOpaque(false);
        stats.add(statCard("Doanh thu đã cọc", revenue, Ui.ORANGE, null));
        stats.add(statCard("Tổng số đơn hàng", totalOrders, Ui.BLUE, null));
        stats.add(statCard("Đơn chờ xác nhận  ›", pendingOrders, new Color(200, 120, 20), openPendingOrders));
        stats.add(statCard("Sản phẩm đang bán", activeProducts, Ui.GREEN, null));
        stats.add(statCard("Máy cũ có sẵn", usedUnits, new Color(120, 70, 190), null));
        stats.add(statCard("Sắp hết hàng  ›", lowStock, Ui.RED, openLowStock));
        body.add(stats, BorderLayout.NORTH);

        JPanel middle = new JPanel(new GridLayout(1, 2, 16, 0));
        middle.setOpaque(false);
        JPanel chartCard = Ui.card();
        JPanel chartHeader = new JPanel(new BorderLayout());
        chartHeader.setOpaque(false);
        chartHeader.add(Ui.sectionTitle("Doanh thu theo tháng"), BorderLayout.WEST);
        chartHeader.add(period, BorderLayout.EAST);
        chartCard.add(chartHeader, BorderLayout.NORTH);
        chartCard.add(chart, BorderLayout.CENTER);
        middle.add(chartCard);
        JTable topTable = new JTable(topModel);
        Ui.styleTable(topTable);
        Ui.setWidths(topTable, 42, 300, 70, 140);
        middle.add(Ui.wrapTitle("Top 5 sản phẩm bán chạy (không tính đơn đã hủy)", new JScrollPane(topTable)));
        body.add(middle, BorderLayout.CENTER);

        JTable recentTable = new JTable(recentModel);
        Ui.styleTable(recentTable);
        recentTable.getColumnModel().getColumn(5).setCellRenderer(new OrderPanel.StatusRenderer());
        JScrollPane recentScroll = new JScrollPane(recentTable);
        recentScroll.setPreferredSize(new java.awt.Dimension(400, 200));
        body.add(Ui.wrapTitle("Đơn hàng mới nhất", recentScroll), BorderLayout.SOUTH);
        add(body, BorderLayout.CENTER);

        period.addActionListener(event -> updateChart());
    }

    private static JPanel statCard(String title, JLabel value, Color accent, Runnable onClick) {
        Ui.RoundedPanel card = new Ui.RoundedPanel(14, Color.WHITE, Ui.BORDER) {
            @Override
            protected void paintComponent(java.awt.Graphics graphics) {
                super.paintComponent(graphics);
                java.awt.Graphics2D g = (java.awt.Graphics2D) graphics.create();
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(accent);
                g.fillRoundRect(0, 12, 4, Math.max(12, getHeight() - 26), 4, 4);
                g.dispose();
            }
        };
        card.setLayout(new BorderLayout(0, 6));
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 14));
        JLabel label = new JLabel(title);
        label.setForeground(Ui.MUTED);
        label.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        value.setForeground(Ui.INK);
        value.setFont(new Font("Segoe UI", Font.BOLD, 22));
        card.add(label, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        if (onClick != null) {
            card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            card.setToolTipText("Bấm để xem danh sách");
            card.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent event) { onClick.run(); }
                @Override public void mouseEntered(java.awt.event.MouseEvent event) { card.setStrokeColor(accent); }
                @Override public void mouseExited(java.awt.event.MouseEvent event) { card.setStrokeColor(Ui.BORDER); }
            });
        }
        return card;
    }

    @Override
    void reload() {
        ctx.runAsync("Đang tổng hợp số liệu", () -> new Object[] {
                ctx.client().loadDashboardStats(),
                ctx.client().loadOrders(),
                ctx.client().loadAllOrderItems(),
                ctx.client().loadProducts()
        }, result -> {
            DatabaseClient.DashboardStats stats = (DatabaseClient.DashboardStats) result[0];
            @SuppressWarnings("unchecked") List<Order> loadedOrders = (List<Order>) result[1];
            @SuppressWarnings("unchecked") List<OrderItem> items = (List<OrderItem>) result[2];
            @SuppressWarnings("unchecked") List<Product> products = (List<Product>) result[3];
            orders = loadedOrders;
            revenue.setText(BarChart.shortMoney(stats.totalRevenue()) + " ₫");
            revenue.setToolTipText(Ui.money(stats.totalRevenue()));
            totalOrders.setText(Integer.toString(stats.totalOrders()));
            pendingOrders.setText(Integer.toString(stats.pendingOrders()));
            activeProducts.setText(Integer.toString(stats.totalProducts()));
            usedUnits.setText(Integer.toString(stats.availableUsedUnits()));
            long low = products.stream().filter(p -> p.active && p.stockQuantity <= ProductPanel.LOW_STOCK).count();
            lowStock.setText(Long.toString(low));
            updateChart();
            topModel.setRows(topProducts(items, orders));
            recentModel.setRows(orders.subList(0, Math.min(8, orders.size())));
            ctx.setStatus("Đã cập nhật số liệu tổng quan");
        });
    }

    private void updateChart() {
        int months = period.getSelectedIndex() == 1 ? 12 : 6;
        YearMonth current = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        Map<YearMonth, Long> totals = new LinkedHashMap<>();
        for (int i = months - 1; i >= 0; i--) totals.put(current.minusMonths(i), 0L);
        for (Order o : orders) {
            if (!o.countsAsRevenue()) continue;
            OffsetDateTime time = Ui.parseTime(o.createdAt);
            if (time == null) continue;
            YearMonth month = YearMonth.from(time);
            totals.computeIfPresent(month, (key, sum) -> sum + o.totalAmount);
        }
        List<BarChart.Bar> bars = new ArrayList<>();
        totals.forEach((month, sum) -> bars.add(new BarChart.Bar(String.format("T%d/%02d", month.getMonthValue(), month.getYear() % 100), sum)));
        chart.setBars(bars);
    }

    private static List<TopProduct> topProducts(List<OrderItem> items, List<Order> orders) {
        Set<Long> validOrders = new HashSet<>();
        for (Order o : orders) if (!"cancelled".equals(o.status)) validOrders.add(o.id);
        Map<String, long[]> sums = new HashMap<>();
        for (OrderItem item : items) {
            if (!validOrders.contains(item.orderId)) continue;
            long[] sum = sums.computeIfAbsent(item.productNameSnapshot, key -> new long[2]);
            sum[0] += item.quantity;
            sum[1] += item.lineTotal;
        }
        List<Map.Entry<String, long[]>> sorted = new ArrayList<>(sums.entrySet());
        sorted.sort(Comparator.comparingLong((Map.Entry<String, long[]> e) -> e.getValue()[0]).reversed()
                .thenComparing(Comparator.comparingLong((Map.Entry<String, long[]> e) -> e.getValue()[1]).reversed()));
        List<TopProduct> top = new ArrayList<>();
        for (int i = 0; i < Math.min(5, sorted.size()); i++) {
            Map.Entry<String, long[]> e = sorted.get(i);
            top.add(new TopProduct(i + 1, e.getKey(), (int) e.getValue()[0], e.getValue()[1]));
        }
        return top;
    }

    record TopProduct(int rank, String name, int quantity, long amount) {}
}
