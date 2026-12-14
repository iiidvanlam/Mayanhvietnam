package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;

/**
 * Hộp thoại chi tiết sản phẩm đầy đủ trên ứng dụng Desktop Java Swing:
 * thư viện nhiều góc ảnh + phóng to, biến thể (variants), giá kép (Chính hãng / Nhập khẩu),
 * quà tặng, video review, thông số kỹ thuật, trong hộp, máy cũ, yêu thích và so sánh.
 */
final class ProductDetailDialog extends JDialog {
    private final AppContext ctx;
    private final Product product;
    private final Runnable onWishlistToggle;
    private boolean liked;

    private String pricingTier = "official";
    private List<ProductVariant> variants = List.of();
    private ProductVariant selectedVariant;
    private String activeImageUrl = "";

    private final ImageStore.ImageBox mainPhoto = new ImageStore.ImageBox(350, 285);
    private final JLabel priceLabel = new JLabel();
    private final Ui.PillLabel stockPill = Ui.pill("", new Color(234, 248, 240), Ui.GREEN);
    private final JPanel tierBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    private final JPanel variantRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
    private final JSpinner qtySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 99, 1));
    private final JButton addNewBtn = Ui.primary("+  Thêm vào giỏ");
    private final JButton buyNowBtn = Ui.flatButton("Mua ngay", Ui.INK, Color.WHITE, new Color(50, 64, 82), 8);
    private final JButton wishlistBtn = new JButton();
    private final JButton compareBtn = new JButton();

    private final Ui.ListTableModel<UsedUnit> usedModel = new Ui.ListTableModel<>(List.of(
            new Ui.Column<UsedUnit>("Phân hạng", String.class, u -> u.conditionGrade),
            new Ui.Column<UsedUnit>("Chi nhánh", String.class, UsedUnit::branchName),
            new Ui.Column<UsedUnit>("Thông tin / Shutter", String.class, u -> u.shutterCount.isBlank() ? u.notes : u.shutterCount),
            new Ui.Column<UsedUnit>("Phụ kiện kèm", String.class, u -> u.includedAccessories),
            new Ui.Column<UsedUnit>("Bảo hành", String.class, u -> u.warrantyMonths + " tháng"),
            new Ui.Column<UsedUnit>("Giá máy cũ", Ui.Money.class, u -> new Ui.Money(u.price))));
    private final JTable usedTable = new JTable(usedModel);
    private final JButton addUsedBtn = Ui.primary("+ Thêm máy cũ đã chọn vào giỏ");
    private final JTabbedPane detailTabs = new JTabbedPane();

    ProductDetailDialog(Component owner, AppContext ctx, Product product, boolean initiallyLiked, Runnable onWishlistToggle) {
        super(SwingUtilities.getWindowAncestor(owner), product.name, ModalityType.APPLICATION_MODAL);
        this.ctx = ctx;
        this.product = product;
        this.liked = initiallyLiked;
        this.onWishlistToggle = onWishlistToggle;

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(980, 740);
        setMinimumSize(new Dimension(880, 620));
        setLocationRelativeTo(owner);
        buildUi();
        loadAsyncDetails();
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Ui.PAGE);
        root.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        // Phần trên: Trái = ảnh lớn + gallery + phóng to, Phải = giá, biến thể, quà tặng, nút mua
        JPanel topCard = Ui.card();
        topCard.setLayout(new BorderLayout(22, 0));

        JPanel galleryCol = new JPanel(new BorderLayout(0, 8));
        galleryCol.setOpaque(false);
        List<String> images = product.allImages();
        activeImageUrl = images.isEmpty() ? "" : images.get(0);
        mainPhoto.setUrl(activeImageUrl);
        mainPhoto.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        mainPhoto.setToolTipText("Bấm vào ảnh để phóng to");
        mainPhoto.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { openZoomDialog(); }
        });
        galleryCol.add(mainPhoto, BorderLayout.CENTER);

        JPanel galleryBottom = new JPanel(new BorderLayout(0, 6));
        galleryBottom.setOpaque(false);
        if (images.size() > 1) {
            JPanel strip = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            strip.setOpaque(false);
            JPanel[] frames = new JPanel[images.size()];
            for (int i = 0; i < images.size(); i++) {
                String url = images.get(i);
                int idx = i;
                ImageStore.ImageBox thumb = new ImageStore.ImageBox(60, 48);
                thumb.setUrl(url);
                JPanel frame = new JPanel(new BorderLayout());
                frame.setOpaque(false);
                frame.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                frame.setBorder(BorderFactory.createLineBorder(idx == 0 ? Ui.ORANGE : Ui.BORDER, idx == 0 ? 2 : 1));
                frame.add(thumb, BorderLayout.CENTER);
                frames[idx] = frame;
                frame.addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) {
                        activeImageUrl = url;
                        mainPhoto.setUrl(url);
                        for (int j = 0; j < frames.length; j++) {
                            frames[j].setBorder(BorderFactory.createLineBorder(j == idx ? Ui.ORANGE : Ui.BORDER, j == idx ? 2 : 1));
                        }
                    }
                });
                strip.add(frame);
            }
            galleryBottom.add(strip, BorderLayout.NORTH);
        }

        JPanel mediaBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        mediaBtns.setOpaque(false);
        JButton zoomBtn = new JButton("Phóng to ảnh");
        zoomBtn.setFocusPainted(false);
        zoomBtn.addActionListener(e -> openZoomDialog());
        mediaBtns.add(zoomBtn);
        if (product.videoReviewUrl != null && !product.videoReviewUrl.isBlank()) {
            JButton videoBtn = new JButton("Xem Video Review");
            videoBtn.setIcon(NavIcons.of(NavIcons.Kind.PLAY, 12, Ui.ORANGE));
            videoBtn.setIconTextGap(6);
            videoBtn.setFocusPainted(false);
            videoBtn.addActionListener(e -> openBrowser(product.videoReviewUrl));
            mediaBtns.add(videoBtn);
        }
        galleryBottom.add(mediaBtns, BorderLayout.SOUTH);
        galleryCol.add(galleryBottom, BorderLayout.SOUTH);
        topCard.add(galleryCol, BorderLayout.WEST);

        // Cột phải: Thông tin chọn mua
        JPanel infoCol = new JPanel();
        infoCol.setOpaque(false);
        infoCol.setLayout(new BoxLayout(infoCol, BoxLayout.Y_AXIS));

        String sub = product.subType != null && !product.subType.isBlank() ? "  ·  " + Labels.subType(product.subType) : "";
        JLabel meta = new JLabel(product.brandName() + "  ·  " + product.categoryName() + sub + "  ·  SKU: " + product.sku);
        meta.setForeground(Ui.MUTED);
        meta.setFont(meta.getFont().deriveFont(12f));
        meta.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel title = new JLabel("<html><body style='width:480px'>" + ProductCardFactory.escapeHtml(product.name) + "</body></html>");
        title.setForeground(Ui.INK);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18.5f));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        priceLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel badges = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        badges.setOpaque(false);
        badges.setAlignmentX(Component.LEFT_ALIGNMENT);
        badges.add(Ui.pill("BH " + product.warrantyMonths + " tháng", new Color(236, 244, 255), Ui.BLUE));
        badges.add(stockPill);
        if (product.usedCount > 0) {
            badges.add(Ui.pill("Máy cũ: " + product.usedCount + " máy từ " + Ui.money(product.minUsedPrice),
                    new Color(244, 238, 255), Ui.PURPLE));
        }

        tierBox.setOpaque(false);
        tierBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        variantRow.setOpaque(false);
        variantRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        infoCol.add(meta);
        infoCol.add(Box.createVerticalStrut(4));
        infoCol.add(title);
        infoCol.add(Box.createVerticalStrut(8));
        infoCol.add(priceLabel);
        infoCol.add(Box.createVerticalStrut(8));
        infoCol.add(badges);

        if (product.hasImportPrice()) {
            infoCol.add(Box.createVerticalStrut(10));
            rebuildTierButtons();
            infoCol.add(tierBox);
        }

        infoCol.add(Box.createVerticalStrut(8));
        infoCol.add(variantRow);

        if (product.promoGifts != null && !product.promoGifts.isEmpty()) {
            infoCol.add(Box.createVerticalStrut(8));
            Ui.RoundedPanel giftBox = new Ui.RoundedPanel(10, new Color(255, 248, 244), new Color(248, 206, 188));
            giftBox.setLayout(new BorderLayout(0, 4));
            giftBox.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            giftBox.setAlignmentX(Component.LEFT_ALIGNMENT);
            JLabel giftHead = new JLabel("Quà tặng & ưu đãi kèm theo:");
            giftHead.setForeground(Ui.ORANGE);
            giftHead.setFont(giftHead.getFont().deriveFont(Font.BOLD, 12f));
            StringBuilder gHtml = new StringBuilder("<html><body style='width:460px'>");
            for (String g : product.promoGifts) gHtml.append("• ").append(ProductCardFactory.escapeHtml(g)).append("<br/>");
            gHtml.append("</body></html>");
            JLabel giftBody = new JLabel(gHtml.toString());
            giftBody.setForeground(Ui.INK);
            giftBox.add(giftHead, BorderLayout.NORTH);
            giftBox.add(giftBody, BorderLayout.CENTER);
            infoCol.add(giftBox);
        }

        infoCol.add(Box.createVerticalGlue());
        infoCol.add(Box.createVerticalStrut(10));

        JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        actionBar.setOpaque(false);
        actionBar.setAlignmentX(Component.LEFT_ALIGNMENT);
        qtySpinner.setPreferredSize(new Dimension(60, 38));
        buyNowBtn.setFont(buyNowBtn.getFont().deriveFont(Font.BOLD));
        buyNowBtn.setBorder(BorderFactory.createEmptyBorder(11, 16, 11, 16));
        wishlistBtn.setFocusPainted(false);
        compareBtn.setFocusPainted(false);
        actionBar.add(new JLabel("SL:"));
        actionBar.add(qtySpinner);
        actionBar.add(addNewBtn);
        actionBar.add(buyNowBtn);
        actionBar.add(wishlistBtn);
        actionBar.add(compareBtn);
        infoCol.add(actionBar);

        topCard.add(infoCol, BorderLayout.CENTER);
        root.add(topCard, BorderLayout.NORTH);

        // Phần dưới: 4 tab chi tiết (Tổng quan, Thông số kỹ thuật, Trong hộp, Máy cũ)
        detailTabs.addTab("Tổng quan & Nổi bật", buildOverviewTab());
        detailTabs.addTab("Thông số kỹ thuật (" + (product.specsJson == null ? 0 : product.specsJson.size()) + ")", buildSpecsTab());
        detailTabs.addTab("Trong hộp gồm có", buildInBoxTab());
        detailTabs.addTab("Máy cũ có sẵn (" + product.usedCount + ")", buildUsedUnitsTab());
        root.add(detailTabs, BorderLayout.CENTER);

        setContentPane(root);
        updatePricingAndStock();
        updateToggleButtons();

        addNewBtn.addActionListener(e -> addCurrentNewToCart(false));
        buyNowBtn.addActionListener(e -> addCurrentNewToCart(true));
        wishlistBtn.addActionListener(e -> {
            liked = !liked;
            updateToggleButtons();
            onWishlistToggle.run();
        });
        compareBtn.addActionListener(e -> {
            if (!ctx.store().toggleCompare(product.id)) {
                ctx.warn("Chỉ so sánh tối đa " + StoreState.MAX_COMPARE + " sản phẩm. Hãy bỏ bớt trong mục So sánh.");
                return;
            }
            ctx.refreshCompareBadge();
            updateToggleButtons();
        });
    }

    private JPanel buildOverviewTab() {
        JPanel panel = Ui.card();
        StringBuilder text = new StringBuilder();
        if (product.highlightSpecs != null && !product.highlightSpecs.isEmpty()) {
            text.append("ĐIỂM NỔI BẬT:\n");
            for (String h : product.highlightSpecs) text.append("  • ").append(h).append('\n');
            text.append('\n');
        }
        text.append("MÔ TẢ SẢN PHẨM:\n");
        text.append(product.description == null || product.description.isBlank()
                ? "Sản phẩm chính hãng phân phối tại Máy Ảnh Việt Nam. Đầy đủ phụ kiện tiêu chuẩn và bảo hành " + product.warrantyMonths + " tháng."
                : product.description.trim());
        JTextArea area = new JTextArea(text.toString());
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        area.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        area.setCaretPosition(0);
        panel.add(new JScrollPane(area), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildSpecsTab() {
        JPanel panel = Ui.card();
        List<Map.Entry<String, String>> entries = product.specsJson == null
                ? List.of()
                : new ArrayList<>(product.specsJson.entrySet());
        if (entries.isEmpty()) {
            JLabel empty = new JLabel("Chưa có bảng thông số chi tiết cho sản phẩm này.");
            empty.setForeground(Ui.MUTED);
            panel.add(empty, BorderLayout.CENTER);
            return panel;
        }
        Ui.ListTableModel<Map.Entry<String, String>> specModel = new Ui.ListTableModel<>(List.of(
                new Ui.Column<Map.Entry<String, String>>("Thông số", String.class, Map.Entry::getKey),
                new Ui.Column<Map.Entry<String, String>>("Chi tiết", String.class, Map.Entry::getValue)));
        specModel.setRows(entries);
        JTable specTable = new JTable(specModel);
        Ui.styleTable(specTable);
        Ui.setWidths(specTable, 240, 620);
        panel.add(new JScrollPane(specTable), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildInBoxTab() {
        JPanel panel = Ui.card();
        StringBuilder text = new StringBuilder();
        if (product.inTheBox == null || product.inTheBox.isEmpty()) {
            text.append("• Bộ sản phẩm tiêu chuẩn của nhà sản xuất\n• Phiếu bảo hành chính hãng (" + product.warrantyMonths + " tháng)");
        } else {
            for (String item : product.inTheBox) text.append("✓  ").append(item).append('\n');
        }
        JTextArea area = new JTextArea(text.toString());
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        area.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(new JScrollPane(area), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildUsedUnitsTab() {
        JPanel panel = Ui.card();
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(Ui.sectionTitle("Chọn chiếc máy cũ theo ngoại hình & chi nhánh"), BorderLayout.WEST);
        addUsedBtn.setEnabled(false);
        head.add(addUsedBtn, BorderLayout.EAST);
        panel.add(head, BorderLayout.NORTH);

        Ui.styleTable(usedTable);
        Ui.setWidths(usedTable, 120, 130, 220, 200, 80, 120);
        panel.add(new JScrollPane(usedTable), BorderLayout.CENTER);

        usedTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) addUsedBtn.setEnabled(usedTable.getSelectedRow() >= 0);
        });
        addUsedBtn.addActionListener(e -> {
            int row = usedTable.getSelectedRow();
            if (row < 0) return;
            UsedUnit u = usedModel.get(usedTable.convertRowIndexToModel(row));
            if (ctx.session().isGuest()) {
                if (!ctx.store().addGuestCartUsed(product, u)) {
                    ctx.warn("Máy cũ này đã có trong giỏ hàng của bạn.");
                    return;
                }
                ctx.dataChanged();
                ctx.info("Đã thêm máy cũ \"" + product.name + "\" (" + u.conditionGrade + " - " + Ui.money(u.price) + ") vào giỏ hàng!");
                return;
            }
            ctx.runAsync("Đang thêm máy cũ vào giỏ hàng", () -> {
                ctx.client().addToCartUsed(product.id, u.id);
                return null;
            }, ignored -> {
                ctx.dataChanged();
                ctx.info("Đã thêm máy cũ \"" + product.name + "\" (" + u.conditionGrade + " - " + Ui.money(u.price) + ") vào giỏ hàng!");
            });
        });
        return panel;
    }

    private void loadAsyncDetails() {
        ctx.runAsync("Đang tải biến thể & máy cũ", () -> new Object[] {
                ctx.client().loadProductVariants(product.id),
                product.usedCount > 0 ? ctx.client().loadAvailableUsedUnits(product.id) : List.of()
        }, res -> {
            @SuppressWarnings("unchecked") List<ProductVariant> loadedVariants = (List<ProductVariant>) res[0];
            @SuppressWarnings("unchecked") List<UsedUnit> loadedUsed = (List<UsedUnit>) res[1];
            variants = loadedVariants;
            if (!variants.isEmpty()) selectedVariant = variants.get(0);
            rebuildVariantButtons();
            updatePricingAndStock();
            usedModel.setRows(loadedUsed);
            detailTabs.setTitleAt(3, "Máy cũ có sẵn (" + loadedUsed.size() + ")");
        });
    }

    private void rebuildTierButtons() {
        tierBox.removeAll();
        JLabel lbl = new JLabel("Loại giá:");
        lbl.setForeground(Ui.MUTED);
        tierBox.add(lbl);
        JButton offBtn = choicePill("Chính hãng: " + Ui.money(product.effectivePrice()), "official".equals(pricingTier));
        JButton impBtn = choicePill("Nhập khẩu: " + Ui.money(product.effectiveImportPrice()), "import".equals(pricingTier));
        offBtn.addActionListener(e -> { pricingTier = "official"; rebuildTierButtons(); updatePricingAndStock(); });
        impBtn.addActionListener(e -> { pricingTier = "import"; rebuildTierButtons(); updatePricingAndStock(); });
        tierBox.add(offBtn);
        tierBox.add(impBtn);
        tierBox.revalidate();
        tierBox.repaint();
    }

    private void rebuildVariantButtons() {
        variantRow.removeAll();
        if (variants.isEmpty()) {
            variantRow.setVisible(false);
            return;
        }
        variantRow.setVisible(true);
        JLabel lbl = new JLabel("Phiên bản:");
        lbl.setForeground(Ui.MUTED);
        variantRow.add(lbl);
        for (ProductVariant v : variants) {
            boolean active = selectedVariant != null && selectedVariant.id == v.id;
            JButton btn = choicePill(v.label, active);
            btn.addActionListener(e -> {
                selectedVariant = v;
                if (v.thumbnailUrl != null && !v.thumbnailUrl.isBlank()) {
                    activeImageUrl = v.thumbnailUrl;
                    mainPhoto.setUrl(activeImageUrl);
                }
                rebuildVariantButtons();
                updatePricingAndStock();
            });
            variantRow.add(btn);
        }
        variantRow.revalidate();
        variantRow.repaint();
    }

    private void updatePricingAndStock() {
        long unitPrice;
        long discount;
        if ("import".equals(pricingTier) && product.importPrice > 0) {
            unitPrice = product.importPrice;
            discount = product.cashDiscount;
        } else if (selectedVariant != null && selectedVariant.priceOverride > 0
                && selectedVariant.priceOverride != product.officialPrice) {
            unitPrice = selectedVariant.priceOverride;
            discount = 0;
        } else {
            unitPrice = product.officialPrice;
            discount = product.cashDiscount;
        }
        long effective = Math.max(unitPrice - discount, 0);
        StringBuilder html = new StringBuilder("<html><span style='color:#e55b30;font-size:16pt;font-weight:bold'>")
                .append(Ui.money(effective)).append("</span>");
        if (product.originalPrice > effective) {
            html.append(" &nbsp;<span style='color:#8a95a3;text-decoration:line-through;font-size:11pt'>")
                    .append(Ui.money(product.originalPrice)).append("</span>");
        }
        if (discount > 0) {
            html.append(" &nbsp;<span style='color:#228b54;font-size:10pt'>(Giảm ")
                    .append(Ui.money(discount)).append(")</span>");
        }
        html.append("</html>");
        priceLabel.setText(html.toString());

        int stock = selectedVariant != null
                ? Math.min(selectedVariant.stockQuantity, product.stockQuantity)
                : product.stockQuantity;
        stockPill.updateStyle(
                stock > 0 ? "Kho mới: còn " + stock : "Hết hàng mới",
                stock > 0 ? new Color(234, 248, 240) : new Color(253, 236, 236),
                stock > 0 ? Ui.GREEN : Ui.RED);
        qtySpinner.setModel(new SpinnerNumberModel(1, 1, Math.max(1, stock), 1));
        qtySpinner.setEnabled(stock > 0);
        addNewBtn.setEnabled(stock > 0);
        buyNowBtn.setEnabled(stock > 0);
    }

    private void updateToggleButtons() {
        wishlistBtn.setText(liked ? "♥ Đã thích" : "♡ Thích");
        wishlistBtn.setForeground(liked ? Ui.RED : Ui.INK);
        boolean comparing = ctx.store().isComparing(product.id);
        compareBtn.setText(comparing ? "✓ Đang so sánh" : "So sánh");
        compareBtn.setIcon(comparing ? null : NavIcons.of(NavIcons.Kind.COMPARE, 13, Ui.INK));
        compareBtn.setIconTextGap(5);
        compareBtn.setForeground(comparing ? Ui.BLUE : Ui.INK);
    }

    private void addCurrentNewToCart(boolean goToCart) {
        int qty = (Integer) qtySpinner.getValue();
        Long variantId = selectedVariant == null ? null : selectedVariant.id;
        if (ctx.session().isGuest()) {
            ctx.store().addGuestCartNew(product, selectedVariant, pricingTier, qty);
            ctx.dataChanged();
            if (goToCart) {
                dispose();
                ctx.navigate("cart");
            } else {
                ctx.info("Đã thêm \"" + product.name + "\" (SL: " + qty + ") vào giỏ hàng!");
            }
            return;
        }
        ctx.runAsync("Đang thêm vào giỏ hàng", () -> {
            ctx.client().addToCartNew(product.id, variantId, pricingTier, qty);
            return null;
        }, ignored -> {
            ctx.dataChanged();
            if (goToCart) {
                dispose();
                ctx.navigate("cart");
            } else {
                ctx.info("Đã thêm \"" + product.name + "\" (SL: " + qty + ") vào giỏ hàng!");
            }
        });
    }

    private void openZoomDialog() {
        if (activeImageUrl == null || activeImageUrl.isBlank()) return;
        JDialog zoom = new JDialog(this, "Xem ảnh phóng to - " + product.name, ModalityType.APPLICATION_MODAL);
        zoom.setSize(760, 680);
        zoom.setLocationRelativeTo(this);
        ImageStore.ImageBox big = new ImageStore.ImageBox(700, 580);
        big.setUrl(activeImageUrl);
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        p.add(big, BorderLayout.CENTER);
        JButton close = Ui.primary("Đóng");
        close.addActionListener(e -> zoom.dispose());
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        south.setOpaque(false);
        south.add(close);
        p.add(south, BorderLayout.SOUTH);
        zoom.setContentPane(p);
        zoom.setVisible(true);
    }

    private void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI.create(url));
        } catch (Exception error) {
            ctx.showError(error);
        }
    }

    private static JButton choicePill(String text, boolean active) {
        JButton btn = Ui.flatButton(
                text,
                active ? new Color(255, 240, 234) : new Color(245, 247, 250),
                active ? Ui.ORANGE : Ui.INK,
                new Color(255, 232, 222),
                10);
        btn.setFont(btn.getFont().deriveFont(active ? Font.BOLD : Font.PLAIN, 12f));
        btn.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        return btn;
    }
}
