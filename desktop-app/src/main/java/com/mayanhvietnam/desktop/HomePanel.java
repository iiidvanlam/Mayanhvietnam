package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.Timer;

/**
 * Trang chủ Cửa hàng (giao diện mua sắm chính trên ứng dụng Desktop Java Swing):
 * Hero Banner tự chạy, Flash Sale đếm ngược, kệ Máy ảnh/Ống kính (Mới/Cũ), Flycam/Action Cam, Studio/Phụ kiện và Đã xem gần đây.
 */
final class HomePanel extends FeaturePanel {
    private final ScrollableColumn container = new ScrollableColumn();
    private final JScrollPane scrollPane = new JScrollPane(container);

    private List<Product> allProducts = List.of();
    private List<Product> heroProducts = List.of();
    private Set<Long> wishlistIds = new HashSet<>();
    private int heroIndex = 0;

    private boolean showUsedCameras = false;
    private boolean showUsedLenses = false;
    private boolean showActionCam = false;
    private boolean showAccessories = false;

    private final Ui.PillLabel heroBadge = Ui.pill("FLAGSHIP", Ui.ORANGE, Color.WHITE);
    private final JLabel heroTitle = new JLabel("Máy Ảnh Việt Nam");
    private final JLabel heroHighlight = new JLabel(" ");
    private final JLabel heroPrice = new JLabel(" ");
    private final JLabel heroDots = new JLabel(" ");
    private final ImageStore.ImageBox heroPhoto = new ImageStore.ImageBox(290, 212);
    private final JButton heroViewBtn = Ui.primary("Xem sản phẩm ngay");

    private final Ui.PillLabel flashCountdownLabel = Ui.pill("", new Color(255, 236, 230), Ui.ORANGE);
    private OffsetDateTime earliestFlashEnd;
    private final Timer heroTimer;
    private final Timer countdownTimer;

    HomePanel(AppContext ctx) {
        super(ctx, "Trang chủ Cửa hàng", "Sản phẩm nổi bật, Flash Sale và các danh mục máy ảnh, ống kính chính hãng");
        JButton refresh = button("Làm mới");
        JButton viewAll = Ui.primary("Tất cả sản phẩm ›");
        addHeaderAction(refresh);
        addHeaderAction(viewAll);

        container.setBackground(Ui.PAGE);
        container.setLayout(new BoxLayout(container, BoxLayout.Y_AXIS));
        container.setBorder(BorderFactory.createEmptyBorder(2, 2, 20, 8));

        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getViewport().setBackground(Ui.PAGE);
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(28);
        add(scrollPane, BorderLayout.CENTER);

        refresh.addActionListener(e -> reload());
        viewAll.addActionListener(e -> ctx.browseShop(null, false));
        heroViewBtn.addActionListener(e -> {
            if (!heroProducts.isEmpty()) openDetail(heroProducts.get(heroIndex % heroProducts.size()));
        });

        heroTimer = new Timer(5000, e -> {
            if (isShowing() && heroProducts.size() > 1) {
                heroIndex = (heroIndex + 1) % heroProducts.size();
                updateHeroContent();
            }
        });

        countdownTimer = new Timer(1000, e -> {
            if (isShowing()) updateCountdownText();
        });
    }

    @Override
    public void addNotify() {
        super.addNotify();
        heroTimer.start();
        countdownTimer.start();
    }

    @Override
    public void removeNotify() {
        heroTimer.stop();
        countdownTimer.stop();
        super.removeNotify();
    }

    @Override
    void onShown() {
        if (allProducts.isEmpty()) {
            super.onShown();
        } else {
            // Làm mới nhanh trạng thái yêu thích/so sánh/đã xem gần đây khi quay lại Trang chủ
            if (ctx.session().isGuest()) {
                wishlistIds = ctx.store().guestWishlist();
                renderHome();
            } else {
                super.onShown();
            }
        }
    }

    @Override
    void reload() {
        ctx.runAsync("Đang tải Trang chủ", () -> new Object[] {
                ctx.client().loadActiveProducts(),
                ctx.session().isGuest() ? ctx.store().guestWishlist() : ctx.client().loadWishlistProductIds()
        }, result -> {
            @SuppressWarnings("unchecked") List<Product> products = (List<Product>) result[0];
            @SuppressWarnings("unchecked") Set<Long> wish = (Set<Long>) result[1];
            allProducts = products;
            wishlistIds = wish;
            heroProducts = products.stream().filter(p -> p.featured || p.flashSale).limit(6).toList();
            if (heroProducts.isEmpty()) heroProducts = products.stream().limit(5).toList();
            heroIndex = 0;
            computeEarliestFlashEnd();
            renderHome();
            ctx.setStatus("Chào mừng đến Máy Ảnh Việt Nam  ·  " + products.size() + " sản phẩm chính hãng & máy cũ");
        });
    }

    private void computeEarliestFlashEnd() {
        earliestFlashEnd = null;
        OffsetDateTime now = OffsetDateTime.now();
        for (Product p : allProducts) {
            if (!p.flashSale || p.promoEndAt == null || p.promoEndAt.isBlank()) continue;
            OffsetDateTime t = Ui.parseTime(p.promoEndAt);
            if (t != null && t.isAfter(now) && (earliestFlashEnd == null || t.isBefore(earliestFlashEnd))) {
                earliestFlashEnd = t;
            }
        }
    }

    private void updateCountdownText() {
        if (earliestFlashEnd == null) {
            flashCountdownLabel.setText("Ưu đãi giới hạn hôm nay");
            return;
        }
        Duration diff = Duration.between(OffsetDateTime.now(), earliestFlashEnd);
        if (diff.isNegative() || diff.isZero()) {
            flashCountdownLabel.setText("Ưu đãi đang diễn ra");
            return;
        }
        long days = diff.toDays();
        long hours = diff.toHours() % 24;
        long mins = diff.toMinutes() % 60;
        long secs = diff.toSeconds() % 60;
        flashCountdownLabel.setText(days > 0
                ? String.format("Kết thúc sau: %d ngày %02d:%02d:%02d", days, hours, mins, secs)
                : String.format("Kết thúc sau: %02d:%02d:%02d", hours, mins, secs));
    }

    private void renderHome() {
        container.removeAll();
        if (!heroProducts.isEmpty()) {
            container.add(createHeroBanner());
            container.add(Box.createVerticalStrut(18));
            updateHeroContent();
        }

        // 1. Flash Sale
        List<Product> flash = allProducts.stream().filter(p -> p.flashSale).limit(4).toList();
        if (!flash.isEmpty()) {
            updateCountdownText();
            container.add(createShelf(
                    "Flash Sale Nổi Bật",
                    flashCountdownLabel,
                    null, null, false, null,
                    () -> ctx.browseShop(null, false),
                    flash));
            container.add(Box.createVerticalStrut(18));
        }

        // 2. Máy ảnh (Mới / Máy cũ)
        List<Product> cameras = allProducts.stream()
                .filter(p -> "camera".equals(p.productType) || "video_camera".equals(p.productType))
                .filter(p -> !showUsedCameras || p.usedCount > 0)
                .limit(4).toList();
        container.add(createShelf(
                "Máy ảnh & Máy quay",
                null,
                "Hàng mới", "Có máy cũ", showUsedCameras,
                used -> { showUsedCameras = used; renderHome(); },
                () -> ctx.browseShop("camera", showUsedCameras),
                cameras));
        container.add(Box.createVerticalStrut(18));

        // 3. Ống kính (Mới / Máy cũ)
        List<Product> lenses = allProducts.stream()
                .filter(p -> "lens".equals(p.productType))
                .filter(p -> !showUsedLenses || p.usedCount > 0)
                .limit(4).toList();
        container.add(createShelf(
                "Ống kính chuyên nghiệp",
                null,
                "Hàng mới", "Có máy cũ", showUsedLenses,
                used -> { showUsedLenses = used; renderHome(); },
                () -> ctx.browseShop("lens", showUsedLenses),
                lenses));
        container.add(Box.createVerticalStrut(18));

        // 4. Flycam / Action Cam
        List<Product> aerial = allProducts.stream()
                .filter(p -> showActionCam ? "action_camera".equals(p.productType) : "flycam".equals(p.productType))
                .limit(4).toList();
        container.add(createShelf(
                "Flycam & Action Camera",
                null,
                "Flycam", "Action Cam", showActionCam,
                action -> { showActionCam = action; renderHome(); },
                () -> ctx.browseShop(showActionCam ? "action_camera" : "flycam", false),
                aerial));
        container.add(Box.createVerticalStrut(18));

        // 5. Studio & Phụ kiện
        List<Product> studioAcc = allProducts.stream()
                .filter(p -> showAccessories ? "accessory".equals(p.productType) : "studio".equals(p.productType))
                .limit(4).toList();
        container.add(createShelf(
                "Thiết bị Studio & Phụ kiện",
                null,
                "Studio & Gimbal", "Phụ kiện", showAccessories,
                acc -> { showAccessories = acc; renderHome(); },
                () -> ctx.browseShop(showAccessories ? "accessory" : "studio", false),
                studioAcc));

        // 6. Đã xem gần đây
        List<Long> recentIds = ctx.store().recentlyViewedIds();
        if (!recentIds.isEmpty()) {
            Map<Long, Product> byId = new HashMap<>();
            for (Product p : allProducts) byId.put(p.id, p);
            List<Product> recent = new ArrayList<>();
            for (Long id : recentIds) {
                Product p = byId.get(id);
                if (p != null) recent.add(p);
                if (recent.size() == 4) break;
            }
            if (!recent.isEmpty()) {
                container.add(Box.createVerticalStrut(18));
                container.add(createShelf("Đã xem gần đây", null, null, null, false, null, null, recent));
            }
        }

        container.revalidate();
        container.repaint();
    }

    private JPanel createHeroBanner() {
        JPanel banner = new JPanel(new BorderLayout(24, 0)) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                g.setPaint(new GradientPaint(0, 0, new Color(20, 28, 40), w, h, new Color(40, 54, 76)));
                g.fillRoundRect(0, 0, w, h, 18, 18);
                g.setColor(new Color(232, 86, 42, 28));
                g.drawOval(w - 360, -70, 320, 320);
                g.setColor(new Color(255, 255, 255, 16));
                g.drawOval(w - 320, -30, 240, 240);
                g.dispose();
            }
        };
        banner.setOpaque(false);
        banner.setBorder(BorderFactory.createEmptyBorder(22, 30, 22, 28));
        banner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 254));
        banner.setPreferredSize(new Dimension(960, 254));
        banner.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));

        heroBadge.setAlignmentX(Component.LEFT_ALIGNMENT);

        heroTitle.setForeground(Color.WHITE);
        heroTitle.setFont(heroTitle.getFont().deriveFont(Font.BOLD, 21f));
        heroTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        heroHighlight.setForeground(new Color(200, 212, 226));
        heroHighlight.setFont(heroHighlight.getFont().deriveFont(12.5f));
        heroHighlight.setAlignmentX(Component.LEFT_ALIGNMENT);

        heroPrice.setForeground(new Color(255, 168, 128));
        heroPrice.setFont(heroPrice.getFont().deriveFont(Font.BOLD, 20f));
        heroPrice.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        controls.setOpaque(false);
        controls.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton prev = Ui.flatButton("‹", new Color(62, 78, 98), Color.WHITE, new Color(84, 102, 126), 8);
        prev.setBorder(BorderFactory.createEmptyBorder(8, 13, 8, 13));
        JButton next = Ui.flatButton("›", new Color(62, 78, 98), Color.WHITE, new Color(84, 102, 126), 8);
        next.setBorder(BorderFactory.createEmptyBorder(8, 13, 8, 13));
        heroDots.setForeground(new Color(180, 194, 210));
        prev.addActionListener(e -> {
            if (heroProducts.size() > 1) {
                heroIndex = (heroIndex - 1 + heroProducts.size()) % heroProducts.size();
                updateHeroContent();
            }
        });
        next.addActionListener(e -> {
            if (heroProducts.size() > 1) {
                heroIndex = (heroIndex + 1) % heroProducts.size();
                updateHeroContent();
            }
        });
        controls.add(heroViewBtn);
        controls.add(prev);
        controls.add(next);
        controls.add(heroDots);

        left.add(heroBadge);
        left.add(Box.createVerticalStrut(10));
        left.add(heroTitle);
        left.add(Box.createVerticalStrut(6));
        left.add(heroHighlight);
        left.add(Box.createVerticalStrut(10));
        left.add(heroPrice);
        left.add(Box.createVerticalGlue());
        left.add(controls);

        banner.add(left, BorderLayout.CENTER);
        banner.add(heroPhoto, BorderLayout.EAST);
        return banner;
    }

    private void updateHeroContent() {
        if (heroProducts.isEmpty()) return;
        Product p = heroProducts.get(heroIndex % heroProducts.size());
        String badge = p.promoBadge != null && !p.promoBadge.isBlank() ? p.promoBadge
                : p.flashSale ? "FLASH SALE" : "FLAGSHIP CHÍNH HÃNG";
        heroBadge.setText(badge);
        heroTitle.setText("<html><body style='width:520px'>" + ProductCardFactory.escapeHtml(p.name) + "</body></html>");
        String hl = p.highlightSpecs != null && !p.highlightSpecs.isEmpty()
                ? p.highlightSpecs.get(0)
                : p.brandName() + " · " + p.categoryName() + " · BH " + p.warrantyMonths + " tháng";
        if (hl.length() > 95) hl = hl.substring(0, 92) + "…";
        heroHighlight.setText(hl);
        heroPrice.setText(Ui.money(p.effectivePrice()));
        heroPhoto.setUrl(p.thumbnailUrl);
        StringBuilder dots = new StringBuilder("  ");
        for (int i = 0; i < heroProducts.size(); i++) dots.append(i == heroIndex ? "● " : "○ ");
        heroDots.setText(dots.toString());
    }

    private JPanel createShelf(
            String title,
            JLabel badgeLabel,
            String tabA,
            String tabB,
            boolean tabBSelected,
            java.util.function.Consumer<Boolean> onToggle,
            Runnable onViewAll,
            List<Product> products) {

        JPanel section = new JPanel(new BorderLayout(0, 10));
        section.setOpaque(false);
        section.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel head = new JPanel(new BorderLayout(10, 0));
        head.setOpaque(false);

        JPanel leftHead = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leftHead.setOpaque(false);
        JLabel titleLbl = new JLabel(title);
        titleLbl.setForeground(Ui.INK);
        titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 17));
        if (badgeLabel != null) {
            titleLbl.setIcon(NavIcons.of(NavIcons.Kind.BOLT, 16, Ui.ORANGE));
            titleLbl.setIconTextGap(6);
        }
        leftHead.add(titleLbl);
        if (badgeLabel != null) {
            leftHead.add(badgeLabel);
        }
        if (tabA != null && tabB != null && onToggle != null) {
            JButton btnA = togglePill(tabA, !tabBSelected);
            JButton btnB = togglePill(tabB, tabBSelected);
            btnA.addActionListener(e -> onToggle.accept(false));
            btnB.addActionListener(e -> onToggle.accept(true));
            leftHead.add(btnA);
            leftHead.add(btnB);
        }
        head.add(leftHead, BorderLayout.WEST);

        if (onViewAll != null) {
            JButton more = Ui.flatButton("Xem tất cả ›", Ui.PAGE, Ui.ORANGE, new Color(255, 238, 232), 6);
            more.setFont(more.getFont().deriveFont(Font.BOLD, 12f));
            more.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
            more.addActionListener(e -> onViewAll.run());
            head.add(more, BorderLayout.EAST);
        }
        section.add(head, BorderLayout.NORTH);

        if (products.isEmpty()) {
            JLabel empty = new JLabel("Chưa có sản phẩm phù hợp trong nhóm này.");
            empty.setForeground(Ui.MUTED);
            empty.setBorder(BorderFactory.createEmptyBorder(14, 12, 14, 12));
            section.add(empty, BorderLayout.CENTER);
        } else {
            JPanel row = new JPanel(new GridLayout(1, 4, 14, 0));
            row.setOpaque(false);
            for (Product p : products) {
                row.add(ProductCardFactory.create(
                        p, ctx, wishlistIds,
                        () -> toggleWishlist(p),
                        () -> toggleCompare(p),
                        () -> openDetail(p),
                        () -> quickAddToCart(p)));
            }
            for (int i = products.size(); i < 4; i++) {
                JPanel spacer = new JPanel();
                spacer.setOpaque(false);
                row.add(spacer);
            }
            section.add(row, BorderLayout.CENTER);
        }
        return section;
    }

    private static JButton togglePill(String text, boolean active) {
        JButton btn = Ui.flatButton(
                text,
                active ? Ui.INK : Color.WHITE,
                active ? Color.WHITE : Ui.MUTED,
                active ? new Color(52, 66, 84) : new Color(238, 241, 245),
                14);
        btn.setFont(btn.getFont().deriveFont(active ? Font.BOLD : Font.PLAIN, 11.5f));
        btn.setBorder(BorderFactory.createEmptyBorder(5, 11, 5, 11));
        return btn;
    }

    private void openDetail(Product p) {
        ctx.store().recordViewed(p.id);
        new ProductDetailDialog(this, ctx, p, wishlistIds.contains(p.id), () -> toggleWishlist(p)).setVisible(true);
        if (ctx.session().isGuest()) wishlistIds = ctx.store().guestWishlist();
        renderHome();
    }

    private void toggleWishlist(Product p) {
        if (ctx.session().isGuest()) {
            ctx.store().toggleGuestWishlist(p.id);
            wishlistIds = ctx.store().guestWishlist();
            renderHome();
            return;
        }
        boolean liked = wishlistIds.contains(p.id);
        ctx.runAsync(liked ? "Đang bỏ yêu thích" : "Đang thêm yêu thích", () -> {
            if (liked) ctx.client().removeWishlist(p.id);
            else ctx.client().addWishlist(p.id);
            return !liked;
        }, nowLiked -> {
            if (nowLiked) wishlistIds.add(p.id);
            else wishlistIds.remove(p.id);
            renderHome();
        });
    }

    private void toggleCompare(Product p) {
        if (!ctx.store().toggleCompare(p.id)) {
            ctx.warn("Chỉ có thể so sánh tối đa " + StoreState.MAX_COMPARE + " sản phẩm cùng lúc. Hãy bấm nút So sánh trên thanh tiêu đề để xem hoặc bỏ bớt.");
            return;
        }
        ctx.refreshCompareBadge();
        renderHome();
    }

    private void quickAddToCart(Product p) {
        if (ctx.session().isGuest()) {
            ctx.store().addGuestCartNew(p, null, "official", 1);
            ctx.dataChanged();
            ctx.info("Đã thêm \"" + p.name + "\" vào giỏ hàng!");
            return;
        }
        ctx.runAsync("Đang thêm vào giỏ hàng", () -> {
            ctx.client().addToCartNew(p.id, null, "official", 1);
            return null;
        }, ignored -> {
            ctx.dataChanged();
            ctx.info("Đã thêm \"" + p.name + "\" vào giỏ hàng!");
        });
    }

    private static final class ScrollableColumn extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 28; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 260; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
