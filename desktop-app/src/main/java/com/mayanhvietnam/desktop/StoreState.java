package com.mayanhvietnam.desktop;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Lưu trạng thái phiên mua sắm phía client trên ứng dụng Desktop Java Swing:
 * danh sách so sánh (tối đa 3 sản phẩm), sản phẩm đã xem gần đây, giỏ hàng & yêu thích cho khách vãng lai.
 */
final class StoreState {
    static final int MAX_COMPARE = 3;
    private static final int MAX_RECENT = 12;

    private final List<Long> compareIds = new ArrayList<>();
    private final List<Long> recentlyViewedIds = new ArrayList<>();
    private final Set<Long> guestWishlist = new LinkedHashSet<>();
    private final List<CartItem> guestCart = new ArrayList<>();
    private final AtomicLong localCartSeq = new AtomicLong(1);

    // ------------------------------------------------------------------ So sánh

    synchronized List<Long> compareIds() { return List.copyOf(compareIds); }

    synchronized boolean isComparing(long productId) { return compareIds.contains(productId); }

    synchronized int compareCount() { return compareIds.size(); }

    /** Trả về true nếu đã thêm/bỏ thành công, false nếu đã đủ 3 sản phẩm. */
    synchronized boolean toggleCompare(long productId) {
        if (compareIds.remove(productId)) return true;
        if (compareIds.size() >= MAX_COMPARE) return false;
        compareIds.add(productId);
        return true;
    }

    synchronized void removeCompare(long productId) { compareIds.remove(productId); }

    synchronized void clearCompare() { compareIds.clear(); }

    // ------------------------------------------------------------------ Đã xem gần đây

    synchronized void recordViewed(long productId) {
        recentlyViewedIds.remove(productId);
        recentlyViewedIds.add(0, productId);
        while (recentlyViewedIds.size() > MAX_RECENT) recentlyViewedIds.remove(recentlyViewedIds.size() - 1);
    }

    synchronized List<Long> recentlyViewedIds() { return List.copyOf(recentlyViewedIds); }

    // ------------------------------------------------------------------ Yêu thích & Giỏ hàng khách vãng lai

    synchronized Set<Long> guestWishlist() { return new LinkedHashSet<>(guestWishlist); }

    synchronized boolean toggleGuestWishlist(long productId) {
        if (!guestWishlist.remove(productId)) {
            guestWishlist.add(productId);
            return true;
        }
        return false;
    }

    synchronized List<CartItem> guestCart() { return List.copyOf(guestCart); }

    synchronized void addGuestCartNew(Product product, ProductVariant variant, String pricingTier, int qty) {
        Long variantId = variant == null ? null : variant.id;
        String tier = pricingTier == null || pricingTier.isBlank() ? "official" : pricingTier;
        for (CartItem item : guestCart) {
            if ("new".equals(item.itemType)
                    && item.productId == product.id
                    && Objects.equals(item.variantId, variantId)
                    && tier.equals(item.pricingTier)) {
                item.quantity = Math.min(item.quantity + qty, Math.max(1, item.maxStock()));
                return;
            }
        }
        CartItem item = new CartItem();
        item.id = localCartSeq.getAndIncrement();
        item.productId = product.id;
        item.variantId = variantId;
        item.itemType = "new";
        item.pricingTier = tier;
        item.quantity = Math.max(1, qty);
        item.product = product;
        item.variant = variant;
        guestCart.add(item);
    }

    synchronized boolean addGuestCartUsed(Product product, UsedUnit unit) {
        for (CartItem item : guestCart) {
            if ("used".equals(item.itemType) && Objects.equals(item.usedUnitId, unit.id)) return false;
        }
        CartItem item = new CartItem();
        item.id = localCartSeq.getAndIncrement();
        item.productId = product.id;
        item.usedUnitId = unit.id;
        item.itemType = "used";
        item.pricingTier = "official";
        item.quantity = 1;
        item.product = product;
        item.usedUnit = unit;
        guestCart.add(item);
        return true;
    }

    synchronized void updateGuestCartQty(long id, int qty) {
        if (qty <= 0) {
            removeGuestCartItem(id);
            return;
        }
        for (CartItem item : guestCart) {
            if (item.id == id) {
                item.quantity = qty;
                return;
            }
        }
    }

    synchronized void removeGuestCartItem(long id) {
        guestCart.removeIf(item -> item.id == id);
    }

    synchronized void clearGuestCart() { guestCart.clear(); }

    synchronized void resetAll() {
        compareIds.clear();
        recentlyViewedIds.clear();
        guestWishlist.clear();
        guestCart.clear();
    }
}
