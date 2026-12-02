package com.mayanhvietnam.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.data.model.OrderItem;
import com.mayanhvietnam.app.util.VnPayPaymentSessionStore;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Before;
import org.junit.Test;

public class VnPayPaymentSessionStoreTest {

    private static class FakePrefs implements SharedPreferences {
        final Map<String, Object> map = new HashMap<>();

        @Override public Map<String, ?> getAll() { return new HashMap<>(map); }
        @Override public String getString(String key, String defValue) {
            Object v = map.get(key);
            return v instanceof String ? (String) v : defValue;
        }
        @Override @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key, Set<String> defValues) {
            Object v = map.get(key);
            return v instanceof Set ? new HashSet<>((Set<String>) v) : defValues;
        }
        @Override public int getInt(String key, int defValue) { return defValue; }
        @Override public long getLong(String key, long defValue) { return defValue; }
        @Override public float getFloat(String key, float defValue) { return defValue; }
        @Override public boolean getBoolean(String key, boolean defValue) { return defValue; }
        @Override public boolean contains(String key) { return map.containsKey(key); }

        @Override
        public Editor edit() {
            return new Editor() {
                private final Map<String, Object> put = new HashMap<>();
                private final Set<String> rem = new HashSet<>();
                private boolean clr = false;

                @Override public Editor putString(String k, String v) {
                    if (v == null) rem.add(k); else put.put(k, v);
                    return this;
                }
                @Override public Editor putStringSet(String k, Set<String> v) {
                    if (v == null) rem.add(k); else put.put(k, new HashSet<>(v));
                    return this;
                }
                @Override public Editor putInt(String k, int v) { put.put(k, v); return this; }
                @Override public Editor putLong(String k, long v) { put.put(k, v); return this; }
                @Override public Editor putFloat(String k, float v) { put.put(k, v); return this; }
                @Override public Editor putBoolean(String k, boolean v) { put.put(k, v); return this; }
                @Override public Editor remove(String k) { rem.add(k); put.remove(k); return this; }
                @Override public Editor clear() { clr = true; put.clear(); rem.clear(); return this; }
                @Override public boolean commit() { apply(); return true; }
                @Override public void apply() {
                    if (clr) map.clear();
                    for (String k : rem) map.remove(k);
                    map.putAll(put);
                }
            };
        }

        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
    }

    private FakePrefs prefs;
    private VnPayPaymentSessionStore store;

    @Before
    public void setUp() {
        prefs = new FakePrefs();
        store = VnPayPaymentSessionStore.createForTest(prefs);
    }

    @Test
    public void saveAndLoad_encryptsCapabilityTokenWithOrderCodeAadAndRejectsTampering() {
        String token = "00112233445566778899aabbccddeeff";
        store.save("MAVN-20261201-ABCDE", token);

        assertEquals(token, store.load("MAVN-20261201-ABCDE"));
        String rawStored = prefs.getString("order_MAVN-20261201-ABCDE", null);
        assertNotNull(rawStored);
        assertNotEquals(token, rawStored);

        // Copying ciphertext under another order code must fail GCM AAD verification
        prefs.edit().putString("order_MAVN-20261201-OTHER", rawStored).apply();
        assertEquals("", store.load("MAVN-20261201-OTHER"));

        // Invalid order code or non-hex token rejected
        store.save("../bad/code", token);
        assertEquals("", store.load("../bad/code"));
        store.save("MAVN-20261201-SHORT", "not-32-hex");
        assertEquals("", store.load("MAVN-20261201-SHORT"));
    }

    @Test
    public void orderSnapshots_and_statusUpdates_and_legacyTokenDiscovery_workEndToEnd() {
        // Legacy token saved before snapshot feature existed
        String legacyToken = "aabbccddeeff00112233445566778899";
        store.save("MAVN-20261201-35C46", legacyToken);

        // Full guest order snapshot saved from Checkout
        CartItem cartItem = new CartItem();
        cartItem.setProductId(1L);
        cartItem.setVariantId(10L);
        cartItem.setProductName("Sony Alpha A7 IV");
        cartItem.setItemType("new");
        cartItem.setUnitPrice(47_010_000L);
        cartItem.setDiscountAmount(490_000L);
        cartItem.setQuantity(1);
        cartItem.setConditionLabel("Hàng mới 100% (Chính hãng)");

        Order guestOrder = new Order();
        guestOrder.setOrderCode("MAVN-20261201-GUEST1");
        guestOrder.setPaymentAccessToken("11223344556677889900aabbccddeeff");
        guestOrder.setCustomerName("Khách Test");
        guestOrder.setCustomerPhone("0937148222");
        guestOrder.setShippingAddress("123 Nguyễn Huệ, Q.1");
        guestOrder.setPaymentMethod("BANK_TRANSFER");
        guestOrder.setPaymentStatus("pending_vnpay");
        guestOrder.setStatus("pending");
        guestOrder.setTotalAmount(46_520_000L);
        guestOrder.setDepositAmount(5_000_000L);
        guestOrder.setRemainingAmount(41_520_000L);
        guestOrder.setOrderItems(Collections.singletonList(OrderItem.fromCartItem(cartItem)));

        store.saveOrderSnapshot(guestOrder);

        List<Order> recent = store.loadRecentOrders();
        assertEquals(2, recent.size());
        assertEquals("MAVN-20261201-GUEST1", recent.get(0).getOrderCode());
        assertEquals(1, recent.get(0).getOrderItems().size());
        assertEquals("Sony Alpha A7 IV", recent.get(0).getOrderItems().get(0).getProductNameSnapshot());
        assertEquals("MAVN-20261201-35C46", recent.get(1).getOrderCode());
        assertEquals(legacyToken, recent.get(1).getPaymentAccessToken());

        // Live VNPay status response updates the encrypted snapshot cleanly
        AuthModels.VnPayPaymentStatusResponse statusResp = new AuthModels.VnPayPaymentStatusResponse();
        statusResp.orderCode = "MAVN-20261201-GUEST1";
        statusResp.paymentMethod = "BANK_TRANSFER";
        statusResp.paymentStatus = "deposit_paid";
        statusResp.status = "confirmed";
        statusResp.totalAmount = 46_520_000L;
        statusResp.depositAmount = 5_000_000L;
        statusResp.remainingAmount = 41_520_000L;
        store.updateFromPaymentStatus(statusResp);

        Order updated = store.loadOrderSnapshot("MAVN-20261201-GUEST1");
        assertNotNull(updated);
        assertEquals("deposit_paid", updated.getPaymentStatus());
        assertEquals("confirmed", updated.getStatus());
        assertTrue(updated.hasDeposit());
        assertFalse(updated.getPaymentAccessToken().isEmpty());
    }
}
