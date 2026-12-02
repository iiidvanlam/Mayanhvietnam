package com.mayanhvietnam.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.model.UsedUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Before;
import org.junit.Test;

public class SessionManagerTest {

    private static class InMemorySharedPreferences implements SharedPreferences {
        final Map<String, Object> data = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return new HashMap<>(data);
        }

        @Override
        public String getString(String key, String defValue) {
            Object v = data.get(key);
            return v instanceof String ? (String) v : defValue;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key, Set<String> defValues) {
            Object v = data.get(key);
            return v instanceof Set ? new HashSet<>((Set<String>) v) : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            Object v = data.get(key);
            return v instanceof Integer ? (Integer) v : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            Object v = data.get(key);
            return v instanceof Long ? (Long) v : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            Object v = data.get(key);
            return v instanceof Float ? (Float) v : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            Object v = data.get(key);
            return v instanceof Boolean ? (Boolean) v : defValue;
        }

        @Override
        public boolean contains(String key) {
            return data.containsKey(key);
        }

        @Override
        public Editor edit() {
            return new Editor() {
                private final Map<String, Object> pending = new HashMap<>();
                private final Set<String> removals = new HashSet<>();
                private boolean clearAll = false;

                @Override
                public Editor putString(String key, String value) {
                    if (value == null) removals.add(key);
                    else pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putStringSet(String key, Set<String> values) {
                    if (values == null) removals.add(key);
                    else pending.put(key, new HashSet<>(values));
                    return this;
                }

                @Override
                public Editor putInt(String key, int value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putLong(String key, long value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putFloat(String key, float value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor putBoolean(String key, boolean value) {
                    pending.put(key, value);
                    return this;
                }

                @Override
                public Editor remove(String key) {
                    removals.add(key);
                    pending.remove(key);
                    return this;
                }

                @Override
                public Editor clear() {
                    clearAll = true;
                    pending.clear();
                    removals.clear();
                    return this;
                }

                @Override
                public boolean commit() {
                    apply();
                    return true;
                }

                @Override
                public void apply() {
                    if (clearAll) data.clear();
                    for (String k : removals) data.remove(k);
                    data.putAll(pending);
                }
            };
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}
    }

    private InMemorySharedPreferences prefs;
    private SessionManager sessionManager;

    @Before
    public void setUp() {
        prefs = new InMemorySharedPreferences();
        sessionManager = SessionManager.createForTest(prefs);
    }

    @Test
    public void saveAuthSession_encryptsTokensAtRestAndRoundTripsCleanly() {
        sessionManager.saveAuthSession("eyJhbGci.access.token", "refresh-secret-123", "user-42", "u@test.vn");

        assertTrue(sessionManager.isLoggedIn());
        assertEquals("eyJhbGci.access.token", sessionManager.getAccessToken());
        assertEquals("refresh-secret-123", sessionManager.getRefreshToken());
        assertEquals("user-42", sessionManager.getUserId());
        assertEquals("u@test.vn", sessionManager.getEmail());

        // Stored value in SharedPreferences must NOT be plaintext
        String storedAccess = prefs.getString("access_token", null);
        String storedRefresh = prefs.getString("refresh_token", null);
        assertNotNull(storedAccess);
        assertNotNull(storedRefresh);
        assertNotEquals("eyJhbGci.access.token", storedAccess);
        assertNotEquals("refresh-secret-123", storedRefresh);

        sessionManager.clearAuthSession();
        assertFalse(sessionManager.isLoggedIn());
        assertNull(sessionManager.getAccessToken());
        assertNull(sessionManager.getRefreshToken());
    }

    @Test
    public void getAccessToken_readsLegacyPlaintextAndRecoversFromCorruptedCiphertext() {
        prefs.edit().putString("access_token", "eyJ.legacy.plaintext").apply();
        assertEquals("eyJ.legacy.plaintext", sessionManager.getAccessToken());

        prefs.edit().putString("access_token", "enc:v1:deadbeef:notvalidhex!").apply();
        assertNull(sessionManager.getAccessToken());
        assertFalse(prefs.contains("access_token"));
    }

    @Test
    public void addNewProductToCart_variantDiscountConsistencyMatchesProductDetail() {
        Product p = new Product();
        p.setId(1L);
        p.setName("Sony A7M4");
        p.setOfficialPrice(47_010_000L);
        p.setImportPrice(43_900_000L);
        p.setCashDiscount(490_000L);

        // Case 1: Official variant whose price_override == official_price -> keeps cashDiscount
        sessionManager.addNewProductToCart(p, "official", 10L, "Body Đen", 47_010_000L);
        // Case 2: Official variant with distinct price_override -> no cashDiscount stacking
        sessionManager.addNewProductToCart(p, "official", 11L, "Kit 28-70", 51_500_000L);
        // Case 3: Import tier -> uses importPrice and applies cashDiscount even if customPrice passed
        sessionManager.addNewProductToCart(p, "import", 10L, "Body Đen", 47_010_000L);

        List<CartItem> items = sessionManager.getCartItems();
        assertEquals(3, items.size());

        assertEquals(47_010_000L, items.get(0).getUnitPrice());
        assertEquals(490_000L, items.get(0).getDiscountAmount());
        assertEquals(46_520_000L, items.get(0).getLineTotal());

        assertEquals(51_500_000L, items.get(1).getUnitPrice());
        assertEquals(0L, items.get(1).getDiscountAmount());
        assertEquals(51_500_000L, items.get(1).getLineTotal());

        assertEquals(43_900_000L, items.get(2).getUnitPrice());
        assertEquals(490_000L, items.get(2).getDiscountAmount());
        assertEquals(43_410_000L, items.get(2).getLineTotal());
    }

    @Test
    public void addUsedUnitToCart_deduplicatesAndLocksQuantityToOne() {
        Product p = new Product();
        p.setId(13L);
        p.setName("Sony FE 24-70mm");

        UsedUnit unit = new UsedUnit();
        unit.setId(8L);
        unit.setPrice(38_500_000L);
        unit.setConditionGrade("Like new");
        unit.setWarrantyMonths(12);

        sessionManager.addUsedUnitToCart(p, unit);
        sessionManager.addUsedUnitToCart(p, unit);

        List<CartItem> items = sessionManager.getCartItems();
        assertEquals(1, items.size());
        assertEquals(1, items.get(0).getQuantity());
        assertEquals(Long.valueOf(8L), items.get(0).getUsedUnitId());
    }

    @Test
    public void normalizeVietnamPhone_and_isValidVietnamPhone_handleAllFormats() {
        assertEquals("0900000001", SessionManager.normalizeVietnamPhone("0900 000 001"));
        assertEquals("0900000001", SessionManager.normalizeVietnamPhone("+84 900-000-001"));
        assertEquals("0900000001", SessionManager.normalizeVietnamPhone("+840900000001"));
        assertEquals("0900000001", SessionManager.normalizeVietnamPhone("84900000001"));
        assertEquals("", SessionManager.normalizeVietnamPhone(null));

        assertTrue(SessionManager.isValidVietnamPhone("0900000001"));
        assertTrue(SessionManager.isValidVietnamPhone("+84 900 000 001"));
        assertFalse(SessionManager.isValidVietnamPhone("12345"));
        assertFalse(SessionManager.isValidVietnamPhone("0123456789"));
        assertFalse(SessionManager.isValidVietnamPhone(null));
    }

    @Test
    public void cartStockCap_and_keyBasedUpdateAndRemove_preventOverOrderingAndStaleDeletion() {
        Product p = new Product();
        p.setId(50L);
        p.setName("Sony A7C II");
        p.setOfficialPrice(45_000_000L);
        p.setStockQuantity(5);

        // Variant only has 2 units in stock -> effective cap is min(5, 2) = 2
        sessionManager.addNewProductToCart(p, "official", 77L, "Body Bạc", 45_000_000L, 2);
        sessionManager.addNewProductToCart(p, "official", 77L, "Body Bạc", 45_000_000L, 2);
        sessionManager.addNewProductToCart(p, "official", 77L, "Body Bạc", 45_000_000L, 2);

        List<CartItem> items = sessionManager.getCartItems();
        assertEquals(1, items.size());
        assertEquals(2, items.get(0).getQuantity());
        assertEquals(2, items.get(0).getEffectiveMaxQuantity());

        // Attempting to exceed stock cap via updateCartItemQuantityByKey returns false and keeps clamped qty
        String key = items.get(0).getUniqueCartKey();
        String label = items.get(0).getConditionLabel();
        assertFalse(sessionManager.updateCartItemQuantityByKey(key, label, 5));
        assertEquals(2, sessionManager.getCartItems().get(0).getQuantity());

        // Add another item, then remove the first strictly by key (independent of adapter position)
        sessionManager.addNewProductToCart(p, "official", 78L, "Body Đen", 45_000_000L, 3);
        assertEquals(2, sessionManager.getCartItems().size());

        sessionManager.removeCartItemByKey(key, label);
        List<CartItem> remaining = sessionManager.getCartItems();
        assertEquals(1, remaining.size());
        assertEquals(Long.valueOf(78L), remaining.get(0).getVariantId());
    }

    @Test
    public void recentlyViewed_and_compareList_and_wishlistMerge_workDeterministic() {
        sessionManager.recordRecentlyViewed(10L);
        sessionManager.recordRecentlyViewed(20L);
        sessionManager.recordRecentlyViewed(30L);
        sessionManager.recordRecentlyViewed(10L); // moves 10L to front without duplicate

        List<Long> recent = sessionManager.getRecentlyViewedIds();
        assertEquals(java.util.Arrays.asList(10L, 30L, 20L), recent);

        assertEquals(SessionManager.COMPARE_ADDED, sessionManager.toggleCompareProduct(1L));
        assertEquals(SessionManager.COMPARE_ADDED, sessionManager.toggleCompareProduct(2L));
        assertEquals(SessionManager.COMPARE_ADDED, sessionManager.toggleCompareProduct(3L));
        assertEquals(SessionManager.COMPARE_ADDED, sessionManager.toggleCompareProduct(4L));
        assertEquals(SessionManager.COMPARE_LIMIT_REACHED, sessionManager.toggleCompareProduct(5L));
        assertTrue(sessionManager.isCompared(2L));
        assertFalse(sessionManager.isCompared(5L));

        assertEquals(SessionManager.COMPARE_REMOVED, sessionManager.toggleCompareProduct(2L));
        assertFalse(sessionManager.isCompared(2L));
        assertEquals(3, sessionManager.getCompareProductIds().size());

        sessionManager.toggleWishlist(100L);
        Set<Long> remote = new HashSet<>(java.util.Arrays.asList(200L, 300L));
        Set<Long> merged = sessionManager.mergeRemoteWishlistIds(remote);
        assertEquals(3, merged.size());
        assertTrue(sessionManager.isWishlisted(100L));
        assertTrue(sessionManager.isWishlisted(200L));
        assertTrue(sessionManager.isWishlisted(300L));

        sessionManager.clearAllLocalData();
        assertTrue(sessionManager.getRecentlyViewedIds().isEmpty());
        assertTrue(sessionManager.getCompareProductIds().isEmpty());
        assertTrue(sessionManager.getWishlistIds().isEmpty());
    }
}
