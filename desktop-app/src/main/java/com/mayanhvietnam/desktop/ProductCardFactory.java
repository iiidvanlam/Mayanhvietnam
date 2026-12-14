package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Tạo thẻ sản phẩm dùng chung giữa Trang chủ và Cửa hàng (có ảnh, nhãn KM, yêu thích, so sánh và giỏ hàng). */
final class ProductCardFactory {
    private ProductCardFactory() {}

    static JPanel create(
            Product p,
            AppContext ctx,
            Set<Long> wishlistIds,
            Runnable onToggleWishlist,
            Runnable onToggleCompare,
            Runnable onOpenDetail,
            Runnable onQuickAdd) {

        Ui.RoundedPanel card = Ui.roundedCard(14, 12, 12);
        card.setLayout(new BorderLayout(0, 8));
        card.setPreferredSize(new Dimension(240, 356));

        // Thanh trên: nhãn khuyến mãi / máy cũ + nút so sánh + nút yêu thích
        JPanel topBar = new JPanel(new BorderLayout(4, 0));
        topBar.setOpaque(false);
        topBar.add(resolveBadge(p), BorderLayout.WEST);

        JPanel miniBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
        miniBtns.setOpaque(false);

        boolean comparing = ctx.store().isComparing(p.id);
        JButton cmpBtn = Ui.flatButton(
                comparing ? "✓ SS" : "SS",
                comparing ? new Color(230, 240, 255) : new Color(245, 247, 250),
                comparing ? Ui.BLUE : Ui.MUTED,
                new Color(225, 236, 255),
                12);
        if (!comparing) {
            cmpBtn.setIcon(NavIcons.of(NavIcons.Kind.COMPARE, 11, Ui.MUTED));
            cmpBtn.setIconTextGap(4);
        }
        cmpBtn.setFont(cmpBtn.getFont().deriveFont(Font.BOLD, 10.5f));
        cmpBtn.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
        cmpBtn.setToolTipText(comparing ? "Bỏ khỏi danh sách so sánh" : "Thêm vào so sánh (tối đa 3)");
        cmpBtn.addActionListener(e -> onToggleCompare.run());

        boolean liked = wishlistIds.contains(p.id);
        JButton heart = Ui.flatButton(
                liked ? "♥" : "♡",
                Color.WHITE,
                liked ? Ui.RED : Ui.MUTED,
                new Color(253, 240, 240),
                12);
        heart.setFont(heart.getFont().deriveFont(Font.BOLD, 14f));
        heart.setBorder(BorderFactory.createEmptyBorder(2, 5, 2, 5));
        heart.setToolTipText(liked ? "Bỏ yêu thích" : "Thêm vào yêu thích");
        heart.addActionListener(e -> onToggleWishlist.run());

        miniBtns.add(cmpBtn);
        miniBtns.add(heart);
        topBar.add(miniBtns, BorderLayout.EAST);
        card.add(topBar, BorderLayout.NORTH);

        // Giữa thẻ: ảnh + thông tin
        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.setOpaque(false);

        ImageStore.ImageBox photo = new ImageStore.ImageBox(200, 152);
        photo.setUrl(p.thumbnailUrl);
        photo.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        center.add(photo, BorderLayout.NORTH);

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));

        String sub = p.subType != null && !p.subType.isBlank() ? " · " + Labels.subType(p.subType) : "";
        JLabel brandCat = new JLabel(p.brandName() + sub);
        brandCat.setForeground(Ui.MUTED);
        brandCat.setFont(brandCat.getFont().deriveFont(11f));
        brandCat.setAlignmentX(Component.LEFT_ALIGNMENT);

        String shortName = p.name.length() > 54 ? p.name.substring(0, 52) + "…" : p.name;
        JLabel name = new JLabel("<html><body style='width:155px'>" + escapeHtml(shortName) + "</body></html>");
        name.setForeground(Ui.INK);
        name.setFont(name.getFont().deriveFont(Font.BOLD, 12.5f));
        name.setToolTipText(p.name);
        name.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        name.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel price = new JLabel(Ui.money(p.effectivePrice()));
        price.setForeground(Ui.ORANGE);
        price.setFont(price.getFont().deriveFont(Font.BOLD, 15f));
        price.setAlignmentX(Component.LEFT_ALIGNMENT);

        String subLine;
        if (p.hasImportPrice()) {
            subLine = "Nhập khẩu: " + Ui.money(p.effectiveImportPrice());
        } else if (p.originalPrice > p.effectivePrice()) {
            subLine = "<html><span style='text-decoration:line-through;color:#8a95a3'>" + Ui.money(p.originalPrice) + "</span></html>";
        } else if (p.usedCount > 0) {
            subLine = "Máy cũ từ " + Ui.money(p.minUsedPrice);
        } else {
            subLine = "BH " + p.warrantyMonths + " tháng · Còn " + p.stockQuantity;
        }
        JLabel subPrice = new JLabel(subLine);
        subPrice.setForeground(p.hasImportPrice() ? Ui.BLUE : Ui.MUTED);
        subPrice.setFont(subPrice.getFont().deriveFont(11f));
        subPrice.setAlignmentX(Component.LEFT_ALIGNMENT);

        info.add(brandCat);
        info.add(Box.createVerticalStrut(3));
        info.add(name);
        info.add(Box.createVerticalStrut(6));
        info.add(price);
        info.add(Box.createVerticalStrut(2));
        info.add(subPrice);
        center.add(info, BorderLayout.CENTER);
        card.add(center, BorderLayout.CENTER);

        // Nút đáy thẻ
        JPanel actions = new JPanel(new GridLayout(1, 2, 6, 0));
        actions.setOpaque(false);
        JButton detailBtn = new JButton("Chi tiết");
        detailBtn.setFocusPainted(false);
        detailBtn.setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
        JButton buyBtn;
        if (p.stockQuantity > 0) {
            buyBtn = Ui.primary("+ Giỏ hàng");
            buyBtn.setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
            buyBtn.addActionListener(e -> onQuickAdd.run());
        } else if (p.usedCount > 0) {
            buyBtn = Ui.flatButton("Chọn máy cũ", Ui.BLUE, Color.WHITE, new Color(34, 92, 175), 8);
            buyBtn.setFont(buyBtn.getFont().deriveFont(Font.BOLD));
            buyBtn.setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
            buyBtn.addActionListener(e -> onOpenDetail.run());
        } else {
            buyBtn = Ui.primary("Hết hàng");
            buyBtn.setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
            buyBtn.setEnabled(false);
        }
        detailBtn.addActionListener(e -> onOpenDetail.run());
        actions.add(detailBtn);
        actions.add(buyBtn);
        card.add(actions, BorderLayout.SOUTH);

        MouseAdapter hoverAndOpen = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { onOpenDetail.run(); }
            @Override public void mouseEntered(MouseEvent e) { card.setStrokeColor(Ui.ORANGE); }
            @Override public void mouseExited(MouseEvent e) { card.setStrokeColor(Ui.BORDER); }
        };
        photo.addMouseListener(hoverAndOpen);
        name.addMouseListener(hoverAndOpen);
        card.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { card.setStrokeColor(Ui.ORANGE); }
            @Override public void mouseExited(MouseEvent e) { card.setStrokeColor(Ui.BORDER); }
        });
        return card;
    }

    private static JLabel resolveBadge(Product p) {
        if (p.flashSale) {
            JLabel lbl = miniBadge("FLASH SALE", new Color(255, 236, 230), Ui.ORANGE);
            lbl.setIcon(NavIcons.of(NavIcons.Kind.BOLT, 11, Ui.ORANGE));
            lbl.setIconTextGap(4);
            return lbl;
        }
        if (p.promoBadge != null && !p.promoBadge.isBlank()) return miniBadge(p.promoBadge, new Color(255, 240, 230), Ui.ORANGE);
        if (p.usedCount > 0) return miniBadge("Có " + p.usedCount + " máy cũ", new Color(243, 238, 255), Ui.PURPLE);
        if (p.stockQuantity <= 0) return miniBadge("Hết hàng", new Color(253, 236, 236), Ui.RED);
        return miniBadge("Chính hãng", new Color(235, 248, 240), Ui.GREEN);
    }

    private static JLabel miniBadge(String text, Color bg, Color fg) {
        Ui.PillLabel lbl = Ui.pill(text, bg, fg);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lbl.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        return lbl;
    }

    static String escapeHtml(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
