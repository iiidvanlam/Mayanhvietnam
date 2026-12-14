package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;

/**
 * Màn hình Cửa hàng nâng cao: lưới thẻ ảnh thật + bộ lọc đầy đủ theo loại, danh mục, thương hiệu,
 * dòng chi tiết (sub_type), khoảng giá, tình trạng (mới/máy cũ/Flash Sale), yêu thích và so sánh.
 */
final class ShopPanel extends FeaturePanel {
    private record Option(String code, String label) {
        @Override public String toString() { return label; }
    }

    private static final Category ALL_CATEGORIES = new Category(-1, "Tất cả danh mục");
    private static final Brand ALL_BRANDS = new Brand(-1, "Tất cả thương hiệu");
    private static final Option ALL_TYPES = new Option("", "Tất cả loại SP");
    private static final Option ALL_SUB_TYPES = new Option("", "Tất cả dòng (sub-type)");
    private static final String[] PRICE_RANGES = {
            "Mọi mức giá", "Dưới 5 triệu", "5 – 15 triệu", "15 – 30 triệu", "30 – 50 triệu", "Trên 50 triệu"
    };
    private static final String[] CONDITION_MODES = {
            "Tất cả tình trạng", "Còn hàng mới", "Có máy cũ", "Đang Flash Sale"
    };
    private static final String[] SORT_OPTIONS = {
            "Sắp xếp: Mặc định", "Giá thấp → cao", "Giá cao → thấp", "Ưu tiên có máy cũ"
    };

    private final JTextField search = searchField("Tìm tên máy ảnh, ống kính, SKU, hãng...");
    private final JComboBox<Option> typeFilter = new JComboBox<>();
    private final JComboBox<Category> categoryFilter = new JComboBox<>();
    private final JComboBox<Brand> brandFilter = new JComboBox<>();
    private final JComboBox<Option> subTypeFilter = new JComboBox<>();
    private final JComboBox<String> priceFilter = new JComboBox<>(PRICE_RANGES);
    private final JComboBox<String> conditionFilter = new JComboBox<>(CONDITION_MODES);
    private final JComboBox<String> sortBox = new JComboBox<>(SORT_OPTIONS);
    private final JCheckBox onlyWishlist = new JCheckBox("♥ Yêu thích");
    private final JLabel countLabel = new JLabel(" ");

    private final ScrollableGrid gridPanel = new ScrollableGrid();
    private final JScrollPane scrollPane = new JScrollPane(gridPanel);

    private List<Product> allProducts = List.of();
    private Set<Long> wishlistIds = new HashSet<>();
    private int currentColumns = 4;
    private boolean suppressFilterEvents;

    ShopPanel(AppContext ctx) {
        super(ctx, "Cửa hàng Máy Ảnh Việt Nam", "Tìm kiếm, lọc chuyên sâu theo khoảng giá, dòng máy, tình trạng mới/cũ và so sánh sản phẩm");
        JButton refresh = button("Làm mới");
        JButton goCart = Ui.primary("Xem giỏ hàng");
        addHeaderAction(refresh);
        addHeaderAction(goCart);

        typeFilter.addItem(ALL_TYPES);
        for (ProductType t : ProductType.values()) typeFilter.addItem(new Option(t.value(), t.label()));
        subTypeFilter.addItem(ALL_SUB_TYPES);
        for (Map.Entry<String, String> e : Labels.SUB_TYPES.entrySet()) subTypeFilter.addItem(new Option(e.getKey(), e.getValue()));

        JPanel filterCard = Ui.roundedCard(14, 10, 14);
        filterCard.setLayout(new GridLayout(2, 1, 0, 6));

        JPanel row1 = new JPanel(new BorderLayout(8, 0));
        row1.setOpaque(false);
        JPanel r1Left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        r1Left.setOpaque(false);
        search.setPreferredSize(new Dimension(250, 34));
        r1Left.add(search);
        r1Left.add(typeFilter);
        r1Left.add(categoryFilter);
        r1Left.add(brandFilter);
        row1.add(r1Left, BorderLayout.CENTER);
        countLabel.setForeground(Ui.MUTED);
        row1.add(countLabel, BorderLayout.EAST);

        JPanel row2 = new JPanel(new BorderLayout(8, 0));
        row2.setOpaque(false);
        JPanel r2Left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        r2Left.setOpaque(false);
        onlyWishlist.setOpaque(false);
        r2Left.add(subTypeFilter);
        r2Left.add(priceFilter);
        r2Left.add(conditionFilter);
        r2Left.add(sortBox);
        r2Left.add(onlyWishlist);
        JButton resetBtn = button("Đặt lại bộ lọc");
        resetBtn.addActionListener(e -> resetFilters());
        row2.add(r2Left, BorderLayout.CENTER);
        row2.add(resetBtn, BorderLayout.EAST);

        filterCard.add(row1);
        filterCard.add(row2);

        gridPanel.setBackground(Ui.PAGE);
        gridPanel.setBorder(BorderFactory.createEmptyBorder(4, 2, 16, 8));
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getViewport().setBackground(Ui.PAGE);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(26);

        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.add(filterCard, BorderLayout.NORTH);
        body.add(scrollPane, BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);

        scrollPane.getViewport().addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                int w = scrollPane.getViewport().getWidth();
                int cols = Math.max(2, Math.min(5, w / 250));
                if (cols != currentColumns) {
                    currentColumns = cols;
                    renderCards();
                }
            }
        });

        onTextChange(search, this::safeRender);
        typeFilter.addActionListener(e -> safeRender());
        categoryFilter.addActionListener(e -> safeRender());
        brandFilter.addActionListener(e -> safeRender());
        subTypeFilter.addActionListener(e -> safeRender());
        priceFilter.addActionListener(e -> safeRender());
        conditionFilter.addActionListener(e -> safeRender());
        sortBox.addActionListener(e -> safeRender());
        onlyWishlist.addActionListener(e -> safeRender());
        refresh.addActionListener(e -> reload());
        goCart.addActionListener(e -> ctx.navigate("cart"));
    }

    /** Đặt sẵn bộ lọc khi người dùng bấm "Xem tất cả ›" từ Trang chủ. */
    void applyPresetFilter(String productType, boolean usedOnly) {
        suppressFilterEvents = true;
        search.setText("");
        if (categoryFilter.getItemCount() > 0) categoryFilter.setSelectedIndex(0);
        if (brandFilter.getItemCount() > 0) brandFilter.setSelectedIndex(0);
        subTypeFilter.setSelectedIndex(0);
        priceFilter.setSelectedIndex(0);
        onlyWishlist.setSelected(false);
        typeFilter.setSelectedIndex(0);
        if (productType != null && !productType.isBlank()) {
            for (int i = 0; i < typeFilter.getItemCount(); i++) {
                if (productType.equals(typeFilter.getItemAt(i).code())) {
                    typeFilter.setSelectedIndex(i);
                    break;
                }
            }
        }
        conditionFilter.setSelectedIndex(usedOnly ? 2 : 0);
        suppressFilterEvents = false;
        if (!allProducts.isEmpty()) renderCards();
    }

    private void resetFilters() {
        applyPresetFilter(null, false);
        sortBox.setSelectedIndex(0);
        renderCards();
    }

    private void safeRender() {
        if (!suppressFilterEvents) renderCards();
    }

    @Override
    void onShown() {
        if (allProducts.isEmpty()) {
            super.onShown();
        } else {
            if (ctx.session().isGuest()) wishlistIds = ctx.store().guestWishlist();
            renderCards();
        }
    }

    @Override
    void reload() {
        ctx.runAsync("Đang tải cửa hàng", () -> new Object[] {
                ctx.client().loadCategories(),
                ctx.client().loadBrands(),
                ctx.client().loadActiveProducts(),
                ctx.session().isGuest() ? ctx.store().guestWishlist() : ctx.client().loadWishlistProductIds()
        }, result -> {
            @SuppressWarnings("unchecked") List<Category> categories = (List<Category>) result[0];
            @SuppressWarnings("unchecked") List<Brand> brands = (List<Brand>) result[1];
            @SuppressWarnings("unchecked") List<Product> products = (List<Product>) result[2];
            @SuppressWarnings("unchecked") Set<Long> wish = (Set<Long>) result[3];
            wishlistIds = wish;
            allProducts = products;
            suppressFilterEvents = true;
            refillCombo(categoryFilter, ALL_CATEGORIES, categories.stream().filter(c -> c.isActive).toList());
            refillCombo(brandFilter, ALL_BRANDS, brands.stream().filter(b -> b.isActive).toList());
            suppressFilterEvents = false;
            renderCards();
            ctx.setStatus(products.size() + " sản phẩm đang bán  ·  " + wishlistIds.size() + " sản phẩm yêu thích");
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

    private List<Product> filteredProducts() {
        Option type = (Option) typeFilter.getSelectedItem();
        Category cat = (Category) categoryFilter.getSelectedItem();
        Brand brand = (Brand) brandFilter.getSelectedItem();
        Option sub = (Option) subTypeFilter.getSelectedItem();
        String q = search.getText().trim().toLowerCase(Locale.ROOT);
        boolean favOnly = onlyWishlist.isSelected();
        int priceIdx = priceFilter.getSelectedIndex();
        int condIdx = conditionFilter.getSelectedIndex();

        List<Product> list = new ArrayList<>();
        for (Product p : allProducts) {
            if (favOnly && !wishlistIds.contains(p.id)) continue;
            if (type != null && !type.code().isEmpty()) {
                if ("camera".equals(type.code())) {
                    if (!"camera".equals(p.productType) && !"video_camera".equals(p.productType)) continue;
                } else if (!type.code().equals(p.productType)) continue;
            }
            if (cat != null && cat.id >= 0 && p.categoryId != cat.id) continue;
            if (brand != null && brand.id >= 0 && p.brandId != brand.id) continue;
            if (sub != null && !sub.code().isEmpty() && !sub.code().equalsIgnoreCase(p.subType)) continue;

            long price = p.effectivePrice();
            boolean priceOk = switch (priceIdx) {
                case 1 -> price < 5_000_000L;
                case 2 -> price >= 5_000_000L && price <= 15_000_000L;
                case 3 -> price > 15_000_000L && price <= 30_000_000L;
                case 4 -> price > 30_000_000L && price <= 50_000_000L;
                case 5 -> price > 50_000_000L;
                default -> true;
            };
            if (!priceOk) continue;

            boolean condOk = switch (condIdx) {
                case 1 -> p.stockQuantity > 0;
                case 2 -> p.usedCount > 0;
                case 3 -> p.flashSale;
                default -> true;
            };
            if (!condOk) continue;

            if (!q.isEmpty()) {
                String haystack = (p.sku + " " + p.name + " " + p.brandName() + " " + p.categoryName()
                        + " " + Labels.productType(p.productType) + " " + p.subType).toLowerCase(Locale.ROOT);
                if (!haystack.contains(q)) continue;
            }
            list.add(p);
        }
        switch (sortBox.getSelectedIndex()) {
            case 1 -> list.sort(Comparator.comparingLong(Product::effectivePrice));
            case 2 -> list.sort(Comparator.comparingLong(Product::effectivePrice).reversed());
            case 3 -> list.sort(Comparator.comparingInt((Product p) -> p.usedCount).reversed().thenComparing(p -> p.name));
            default -> {}
        }
        return list;
    }

    private void renderCards() {
        List<Product> items = filteredProducts();
        countLabel.setText(items.size() + " / " + allProducts.size() + " sản phẩm");
        gridPanel.removeAll();
        if (items.isEmpty()) {
            gridPanel.setLayout(new BorderLayout());
            JLabel empty = new JLabel("Không tìm thấy sản phẩm phù hợp với bộ lọc hiện tại.", SwingConstants.CENTER);
            empty.setForeground(Ui.MUTED);
            empty.setFont(empty.getFont().deriveFont(14f));
            empty.setBorder(BorderFactory.createEmptyBorder(80, 20, 80, 20));
            gridPanel.add(empty, BorderLayout.NORTH);
        } else {
            JPanel grid = new JPanel(new GridLayout(0, currentColumns, 14, 14));
            grid.setOpaque(false);
            for (Product p : items) {
                grid.add(ProductCardFactory.create(
                        p, ctx, wishlistIds,
                        () -> toggleWishlist(p),
                        () -> toggleCompare(p),
                        () -> openDetail(p),
                        () -> quickAddToCart(p)));
            }
            int rem = items.size() % currentColumns;
            if (rem > 0) {
                for (int i = 0; i < currentColumns - rem; i++) {
                    JPanel spacer = new JPanel();
                    spacer.setOpaque(false);
                    grid.add(spacer);
                }
            }
            gridPanel.setLayout(new BorderLayout());
            gridPanel.add(grid, BorderLayout.NORTH);
        }
        gridPanel.revalidate();
        gridPanel.repaint();
    }

    private void openDetail(Product p) {
        ctx.store().recordViewed(p.id);
        new ProductDetailDialog(this, ctx, p, wishlistIds.contains(p.id), () -> toggleWishlist(p)).setVisible(true);
        if (ctx.session().isGuest()) wishlistIds = ctx.store().guestWishlist();
        renderCards();
    }

    private void quickAddToCart(Product p) {
        if (ctx.session().isGuest()) {
            ctx.store().addGuestCartNew(p, null, "official", 1);
            ctx.dataChanged();
            ctx.setStatus("Đã thêm \"" + p.name + "\" vào giỏ hàng");
            ctx.info("Đã thêm \"" + p.name + "\" vào giỏ hàng!");
            return;
        }
        ctx.runAsync("Đang thêm vào giỏ hàng", () -> {
            ctx.client().addToCartNew(p.id, null, "official", 1);
            return null;
        }, ignored -> {
            ctx.dataChanged();
            ctx.setStatus("Đã thêm \"" + p.name + "\" vào giỏ hàng");
            ctx.info("Đã thêm \"" + p.name + "\" vào giỏ hàng!");
        });
    }

    private void toggleWishlist(Product p) {
        if (ctx.session().isGuest()) {
            ctx.store().toggleGuestWishlist(p.id);
            wishlistIds = ctx.store().guestWishlist();
            renderCards();
            return;
        }
        boolean currentlyLiked = wishlistIds.contains(p.id);
        ctx.runAsync(currentlyLiked ? "Đang bỏ yêu thích" : "Đang thêm yêu thích", () -> {
            if (currentlyLiked) ctx.client().removeWishlist(p.id);
            else ctx.client().addWishlist(p.id);
            return !currentlyLiked;
        }, nowLiked -> {
            if (nowLiked) wishlistIds.add(p.id);
            else wishlistIds.remove(p.id);
            renderCards();
            ctx.setStatus(allProducts.size() + " sản phẩm đang bán  ·  " + wishlistIds.size() + " sản phẩm yêu thích");
        });
    }

    private void toggleCompare(Product p) {
        if (!ctx.store().toggleCompare(p.id)) {
            ctx.warn("Chỉ có thể so sánh tối đa " + StoreState.MAX_COMPARE + " sản phẩm cùng lúc. Hãy bấm nút So sánh trên thanh tiêu đề để xem hoặc bỏ bớt.");
            return;
        }
        ctx.refreshCompareBadge();
        renderCards();
    }

    private static final class ScrollableGrid extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 26; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 240; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
