package com.mayanhvietnam.app.data.local;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.model.Profile;
import com.mayanhvietnam.app.data.model.UsedUnit;
import com.mayanhvietnam.app.data.remote.AuthInterceptor;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class SessionManager implements AuthInterceptor.SessionTokenStore {
    private static final String PREF_NAME = "mayanhvietnam_prefs";
    private static final String KEY_ACCESS_TOKEN = "access_token";
    private static final String KEY_REFRESH_TOKEN = "refresh_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_PROFILE_JSON = "profile_json";
    private static final String KEY_CART_JSON = "cart_items_json";
    private static final String KEY_WISHLIST_IDS = "wishlist_product_ids";
    private static final String KEY_RECENTLY_VIEWED_JSON = "recently_viewed_ids_json";
    private static final String KEY_COMPARE_IDS_JSON = "compare_product_ids_json";

    public static final int MAX_RECENTLY_VIEWED = 12;
    public static final int MAX_COMPARE_ITEMS = 4;
    public static final int COMPARE_ADDED = 1;
    public static final int COMPARE_REMOVED = 0;
    public static final int COMPARE_LIMIT_REACHED = -1;

    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String KEY_ALIAS = "mayanhvietnam_session_key_v1";
    private static final String AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int GCM_IV_LENGTH_BYTES = 12;
    private static final String PREFIX_KEYSTORE_V1 = "enc:v1:";
    private static final String PREFIX_MEM_V1 = "mem:v1:";
    private static final char[] HEX_DIGITS = "0123456789abcdef".toCharArray();

    private static volatile SessionManager instance;
    private static volatile SecretKey fallbackMemKey;

    private final SharedPreferences prefs;
    private final Gson gson = new Gson();
    private final List<CartChangeListener> cartListeners = new ArrayList<>();
    private final SecureRandom secureRandom = new SecureRandom();

    public interface CartChangeListener {
        void onCartChanged(List<CartItem> items);
    }

    private SessionManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    private SessionManager(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    public static SessionManager getInstance(Context context) {
        if (instance == null) {
            synchronized (SessionManager.class) {
                if (instance == null) {
                    instance = new SessionManager(context);
                }
            }
        }
        return instance;
    }

    /**
     * Tạo instance cô lập phục vụ JVM unit test với SharedPreferences giả lập.
     */
    public static SessionManager createForTest(SharedPreferences testPrefs) {
        if (testPrefs == null) {
            throw new IllegalArgumentException("testPrefs must not be null");
        }
        return new SessionManager(testPrefs);
    }

    public static String normalizeVietnamPhone(String rawPhone) {
        if (rawPhone == null) {
            return "";
        }
        String cleaned = rawPhone.trim().replaceAll("[\\s.\\-()]", "");
        if (cleaned.startsWith("+840")) {
            cleaned = "0" + cleaned.substring(4);
        } else if (cleaned.startsWith("+84")) {
            cleaned = "0" + cleaned.substring(3);
        } else if (cleaned.startsWith("840") && cleaned.length() >= 11 && cleaned.length() <= 12) {
            cleaned = "0" + cleaned.substring(3);
        } else if (cleaned.startsWith("84") && cleaned.length() >= 11 && cleaned.length() <= 12) {
            cleaned = "0" + cleaned.substring(2);
        }
        return cleaned;
    }

    public static boolean isValidVietnamPhone(String rawPhone) {
        String normalized = normalizeVietnamPhone(rawPhone);
        return normalized.matches("^0[2-9][0-9]{8,9}$");
    }

    @Override
    public void saveAuthSession(String accessToken, String refreshToken, String userId, String email) {
        SharedPreferences.Editor editor = prefs.edit();
        if (accessToken != null && !accessToken.trim().isEmpty()) {
            editor.putString(KEY_ACCESS_TOKEN, encryptToken(accessToken.trim()));
        } else {
            editor.remove(KEY_ACCESS_TOKEN);
        }
        if (refreshToken != null && !refreshToken.trim().isEmpty()) {
            editor.putString(KEY_REFRESH_TOKEN, encryptToken(refreshToken.trim()));
        } else {
            editor.remove(KEY_REFRESH_TOKEN);
        }
        editor.putString(KEY_USER_ID, userId);
        editor.putString(KEY_EMAIL, email);
        editor.apply();
    }

    public void saveProfile(Profile profile) {
        if (profile == null) return;
        prefs.edit().putString(KEY_PROFILE_JSON, gson.toJson(profile)).apply();
    }

    public Profile getProfile() {
        String json = prefs.getString(KEY_PROFILE_JSON, null);
        if (json == null || json.isEmpty()) return null;
        try {
            return gson.fromJson(json, Profile.class);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public String getAccessToken() {
        return readEncryptedToken(KEY_ACCESS_TOKEN);
    }

    @Override
    public String getRefreshToken() {
        return readEncryptedToken(KEY_REFRESH_TOKEN);
    }

    @Override
    public String getUserId() {
        return prefs.getString(KEY_USER_ID, null);
    }

    @Override
    public String getEmail() {
        String email = prefs.getString(KEY_EMAIL, "");
        return email != null ? email : "";
    }

    public boolean isLoggedIn() {
        String token = getAccessToken();
        String uid = getUserId();
        return token != null && !token.isEmpty() && uid != null && !uid.isEmpty();
    }

    public boolean isAdmin() {
        Profile p = getProfile();
        return isLoggedIn() && p != null && p.isAdmin();
    }

    @Override
    public void clearAuthSession() {
        prefs.edit()
                .remove(KEY_ACCESS_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_USER_ID)
                .remove(KEY_EMAIL)
                .remove(KEY_PROFILE_JSON)
                .apply();
    }

    private String encryptToken(String plaintext) {
        try {
            SecretKey keyStoreKey = getOrCreateAndroidKeyStoreKey();
            if (keyStoreKey != null) {
                Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
                // AndroidKeyStore randomizes IV automatically on ENCRYPT_MODE
                cipher.init(Cipher.ENCRYPT_MODE, keyStoreKey);
                byte[] iv = cipher.getIV();
                byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
                if (iv != null && iv.length == GCM_IV_LENGTH_BYTES) {
                    return PREFIX_KEYSTORE_V1 + bytesToHex(iv) + ":" + bytesToHex(ciphertext);
                }
            }
        } catch (Exception ignored) {
            // Fall through to in-memory JCE AES-GCM key (e.g., JVM test runtime without AndroidKeyStore)
        }

        try {
            SecretKey memKey = getOrCreateFallbackMemKey();
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, memKey, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return PREFIX_MEM_V1 + bytesToHex(iv) + ":" + bytesToHex(ciphertext);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Unable to encrypt session token", e);
        }
    }

    private String readEncryptedToken(String prefKey) {
        String stored = prefs.getString(prefKey, null);
        if (stored == null || stored.isEmpty()) {
            return null;
        }
        if (stored.startsWith(PREFIX_KEYSTORE_V1)) {
            return decryptWithKey(prefKey, stored.substring(PREFIX_KEYSTORE_V1.length()), true);
        }
        if (stored.startsWith(PREFIX_MEM_V1)) {
            return decryptWithKey(prefKey, stored.substring(PREFIX_MEM_V1.length()), false);
        }
        // Support reading legacy plaintext JWTs stored before token encryption upgrade
        return stored;
    }

    private String decryptWithKey(String prefKey, String payload, boolean useKeyStore) {
        int colonIdx = payload.indexOf(':');
        if (colonIdx <= 0 || colonIdx >= payload.length() - 1) {
            prefs.edit().remove(prefKey).apply();
            return null;
        }
        try {
            byte[] iv = hexToBytes(payload.substring(0, colonIdx));
            byte[] ciphertext = hexToBytes(payload.substring(colonIdx + 1));
            if (iv.length != GCM_IV_LENGTH_BYTES || ciphertext.length == 0) {
                prefs.edit().remove(prefKey).apply();
                return null;
            }
            SecretKey key = useKeyStore ? loadAndroidKeyStoreKey() : getOrCreateFallbackMemKey();
            if (key == null) {
                prefs.edit().remove(prefKey).apply();
                return null;
            }
            Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] plainBytes = cipher.doFinal(ciphertext);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            prefs.edit().remove(prefKey).apply();
            return null;
        }
    }

    private static SecretKey loadAndroidKeyStoreKey() {
        try {
            KeyStore ks = KeyStore.getInstance(KEYSTORE_PROVIDER);
            ks.load(null);
            KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }

    private static synchronized SecretKey getOrCreateAndroidKeyStoreKey() {
        try {
            KeyStore ks = KeyStore.getInstance(KEYSTORE_PROVIDER);
            ks.load(null);
            if (ks.containsAlias(KEY_ALIAS)) {
                KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
                if (entry instanceof KeyStore.SecretKeyEntry) {
                    return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
                }
                ks.deleteEntry(KEY_ALIAS);
            }
            KeyGenerator keyGen = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER);
            KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build();
            keyGen.init(spec);
            return keyGen.generateKey();
        } catch (Exception ignored) {
            return null;
        }
    }

    private static SecretKey getOrCreateFallbackMemKey() throws GeneralSecurityException {
        if (fallbackMemKey == null) {
            synchronized (SessionManager.class) {
                if (fallbackMemKey == null) {
                    KeyGenerator keyGen = KeyGenerator.getInstance("AES");
                    keyGen.init(256);
                    fallbackMemKey = keyGen.generateKey();
                }
            }
        }
        return fallbackMemKey;
    }

    private static String bytesToHex(byte[] bytes) {
        char[] chars = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int v = bytes[i] & 0xFF;
            chars[i * 2] = HEX_DIGITS[v >>> 4];
            chars[i * 2 + 1] = HEX_DIGITS[v & 0x0F];
        }
        return new String(chars);
    }

    private static byte[] hexToBytes(String hex) {
        if (hex == null || (hex.length() & 1) != 0) {
            throw new IllegalArgumentException("Invalid hex string");
        }
        int len = hex.length();
        byte[] out = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            int hi = Character.digit(hex.charAt(i), 16);
            int lo = Character.digit(hex.charAt(i + 1), 16);
            if (hi < 0 || lo < 0) {
                throw new IllegalArgumentException("Invalid hex character");
            }
            out[i / 2] = (byte) ((hi << 4) | lo);
        }
        return out;
    }

    public List<CartItem> getCartItems() {
        String json = prefs.getString(KEY_CART_JSON, null);
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            Type type = new TypeToken<List<CartItem>>() {}.getType();
            List<CartItem> list = gson.fromJson(json, type);
            return list != null ? list : new ArrayList<>();
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private void saveCartItems(List<CartItem> items) {
        prefs.edit().putString(KEY_CART_JSON, gson.toJson(items)).apply();
        notifyCartListeners(items);
    }

    public void addNewProductToCart(Product product, String pricingTier, String variantLabel, long customPrice) {
        addNewProductToCart(product, pricingTier, null, variantLabel, customPrice);
    }

    public void addNewProductToCart(Product product, String pricingTier, Long variantId,
                                    String variantLabel, long customPrice) {
        addNewProductToCart(product, pricingTier, variantId, variantLabel, customPrice, 0);
    }

    public void addNewProductToCart(Product product, String pricingTier, Long variantId,
                                    String variantLabel, long customPrice, int variantStock) {
        if (product == null) return;
        List<CartItem> items = getCartItems();

        String normalizedTier = "import".equalsIgnoreCase(pricingTier) ? "import" : "official";
        int availableStock = product.getStockQuantity();
        if (variantStock > 0) {
            availableStock = availableStock > 0 ? Math.min(availableStock, variantStock) : variantStock;
        }

        CartItem newItem = new CartItem();
        newItem.setProductId(product.getId());
        newItem.setProductName(product.getName());
        newItem.setThumbnailUrl(product.getThumbnailUrl());
        newItem.setItemType("new");
        newItem.setPricingTier(normalizedTier);
        newItem.setVariantId(variantId);
        newItem.setMaxStock(availableStock);

        long basePrice;
        long discount;
        boolean useCustomOverride = !"import".equals(normalizedTier)
                && customPrice > 0L
                && customPrice != product.getOfficialPrice();
        if (useCustomOverride) {
            basePrice = customPrice;
            discount = 0L;
        } else {
            basePrice = ("import".equals(normalizedTier) && product.getImportPrice() > 0L)
                    ? product.getImportPrice()
                    : product.getOfficialPrice();
            long rawDiscount = Math.max(0L, product.getCashDiscount());
            discount = basePrice > 0L ? Math.min(basePrice, rawDiscount) : 0L;
        }

        newItem.setUnitPrice(basePrice);
        newItem.setDiscountAmount(discount);

        String tierText = "import".equals(normalizedTier) ? "Giá tốt / Nhập khẩu" : "Chính hãng";
        String varText = (variantLabel != null && !variantLabel.trim().isEmpty())
                ? (" - " + variantLabel.trim()) : "";
        newItem.setConditionLabel("Hàng mới 100% (" + tierText + varText + ")");
        newItem.setGiftSummary(product.getFirstGiftSummary());
        newItem.setQuantity(1);

        for (CartItem existing : items) {
            if (!existing.isUsedItem()
                    && existing.getUniqueCartKey().equals(newItem.getUniqueCartKey())
                    && existing.getConditionLabel().equals(newItem.getConditionLabel())) {
                if (availableStock > 0) {
                    existing.setMaxStock(availableStock);
                }
                int maxAllowed = existing.getEffectiveMaxQuantity();
                existing.setQuantity(Math.min(existing.getQuantity() + 1, maxAllowed));
                saveCartItems(items);
                return;
            }
        }

        items.add(newItem);
        saveCartItems(items);
    }

    public void addUsedUnitToCart(Product product, UsedUnit usedUnit) {
        if (product == null || usedUnit == null) return;
        List<CartItem> items = getCartItems();

        for (CartItem existing : items) {
            if (existing.isUsedItem() && existing.getUsedUnitId() != null
                    && existing.getUsedUnitId() == usedUnit.getId()) {
                return;
            }
        }

        CartItem item = new CartItem();
        item.setProductId(product.getId());
        item.setProductName(product.getName());
        item.setThumbnailUrl(product.getThumbnailUrl());
        item.setItemType("used");
        item.setUsedUnitId(usedUnit.getId());
        item.setUnitPrice(usedUnit.getPrice());
        item.setDiscountAmount(0L);
        item.setQuantity(1);
        item.setConditionLabel("Hàng cũ: " + usedUnit.getConditionGrade()
                + " (" + usedUnit.getBranchName() + " • BH " + usedUnit.getWarrantyMonths() + " tháng)");
        item.setGiftSummary("Phụ kiện kèm: " + usedUnit.getIncludedAccessories());

        items.add(item);
        saveCartItems(items);
    }

    public void updateCartItemQuantity(int position, int newQuantity) {
        List<CartItem> items = getCartItems();
        if (position < 0 || position >= items.size()) return;
        if (newQuantity <= 0) {
            items.remove(position);
        } else {
            CartItem target = items.get(position);
            int clamped = Math.min(newQuantity, target.getEffectiveMaxQuantity());
            target.setQuantity(clamped);
        }
        saveCartItems(items);
    }

    public boolean updateCartItemQuantityByKey(String uniqueCartKey, String conditionLabel, int newQuantity) {
        if (uniqueCartKey == null) return false;
        List<CartItem> items = getCartItems();
        for (int i = 0; i < items.size(); i++) {
            CartItem item = items.get(i);
            if (uniqueCartKey.equals(item.getUniqueCartKey())
                    && (conditionLabel == null || conditionLabel.equals(item.getConditionLabel()))) {
                if (newQuantity <= 0) {
                    items.remove(i);
                    saveCartItems(items);
                    return true;
                }
                int maxAllowed = item.getEffectiveMaxQuantity();
                int clamped = Math.min(newQuantity, maxAllowed);
                boolean hitCap = newQuantity > maxAllowed;
                item.setQuantity(clamped);
                saveCartItems(items);
                return !hitCap;
            }
        }
        return false;
    }

    public void removeCartItem(int position) {
        List<CartItem> items = getCartItems();
        if (position >= 0 && position < items.size()) {
            items.remove(position);
            saveCartItems(items);
        }
    }

    public void removeCartItemByKey(String uniqueCartKey, String conditionLabel) {
        if (uniqueCartKey == null) return;
        List<CartItem> items = getCartItems();
        for (int i = 0; i < items.size(); i++) {
            CartItem item = items.get(i);
            if (uniqueCartKey.equals(item.getUniqueCartKey())
                    && (conditionLabel == null || conditionLabel.equals(item.getConditionLabel()))) {
                items.remove(i);
                saveCartItems(items);
                return;
            }
        }
    }

    public void clearCart() {
        saveCartItems(new ArrayList<>());
    }

    public int getTotalCartCount() {
        int total = 0;
        for (CartItem item : getCartItems()) {
            total += item.getQuantity();
        }
        return total;
    }

    public void addCartChangeListener(CartChangeListener listener) {
        if (listener != null && !cartListeners.contains(listener)) {
            cartListeners.add(listener);
        }
    }

    public void removeCartChangeListener(CartChangeListener listener) {
        cartListeners.remove(listener);
    }

    private void notifyCartListeners(List<CartItem> items) {
        for (CartChangeListener listener : new ArrayList<>(cartListeners)) {
            listener.onCartChanged(items);
        }
    }

    public Set<Long> getWishlistIds() {
        Set<String> raw = prefs.getStringSet(KEY_WISHLIST_IDS, new HashSet<>());
        Set<Long> result = new HashSet<>();
        if (raw != null) {
            for (String s : raw) {
                try {
                    result.add(Long.parseLong(s));
                } catch (NumberFormatException ignored) {}
            }
        }
        return result;
    }

    public boolean isWishlisted(long productId) {
        return getWishlistIds().contains(productId);
    }

    public boolean toggleWishlist(long productId) {
        Set<String> current = new HashSet<>(prefs.getStringSet(KEY_WISHLIST_IDS, new HashSet<>()));
        String key = String.valueOf(productId);
        boolean added;
        if (current.contains(key)) {
            current.remove(key);
            added = false;
        } else {
            current.add(key);
            added = true;
        }
        prefs.edit().putStringSet(KEY_WISHLIST_IDS, current).apply();
        return added;
    }

    public Set<Long> mergeRemoteWishlistIds(Set<Long> remoteIds) {
        Set<Long> merged = new HashSet<>(getWishlistIds());
        if (remoteIds != null) {
            for (Long id : remoteIds) {
                if (id != null && id > 0L) {
                    merged.add(id);
                }
            }
        }
        Set<String> serialized = new HashSet<>();
        for (Long id : merged) {
            serialized.add(String.valueOf(id));
        }
        prefs.edit().putStringSet(KEY_WISHLIST_IDS, serialized).apply();
        return merged;
    }

    public void clearWishlist() {
        prefs.edit().remove(KEY_WISHLIST_IDS).apply();
    }

    public void recordRecentlyViewed(long productId) {
        if (productId <= 0L) return;
        List<Long> current = getRecentlyViewedIds();
        List<Long> updated = new ArrayList<>();
        updated.add(productId);
        for (Long id : current) {
            if (id != null && id > 0L && id != productId) {
                updated.add(id);
                if (updated.size() >= MAX_RECENTLY_VIEWED) {
                    break;
                }
            }
        }
        prefs.edit().putString(KEY_RECENTLY_VIEWED_JSON, gson.toJson(updated)).apply();
    }

    public List<Long> getRecentlyViewedIds() {
        return readOrderedIdList(KEY_RECENTLY_VIEWED_JSON, MAX_RECENTLY_VIEWED);
    }

    public void clearRecentlyViewed() {
        prefs.edit().remove(KEY_RECENTLY_VIEWED_JSON).apply();
    }

    public List<Long> getCompareProductIds() {
        return readOrderedIdList(KEY_COMPARE_IDS_JSON, MAX_COMPARE_ITEMS);
    }

    public boolean isCompared(long productId) {
        return productId > 0L && getCompareProductIds().contains(productId);
    }

    public int toggleCompareProduct(long productId) {
        if (productId <= 0L) return COMPARE_REMOVED;
        List<Long> current = getCompareProductIds();
        if (current.contains(productId)) {
            current.remove(productId);
            prefs.edit().putString(KEY_COMPARE_IDS_JSON, gson.toJson(current)).apply();
            return COMPARE_REMOVED;
        }
        if (current.size() >= MAX_COMPARE_ITEMS) {
            return COMPARE_LIMIT_REACHED;
        }
        current.add(productId);
        prefs.edit().putString(KEY_COMPARE_IDS_JSON, gson.toJson(current)).apply();
        return COMPARE_ADDED;
    }

    public void removeCompareProduct(long productId) {
        List<Long> current = getCompareProductIds();
        if (current.remove(productId)) {
            prefs.edit().putString(KEY_COMPARE_IDS_JSON, gson.toJson(current)).apply();
        }
    }

    public void clearCompareProducts() {
        prefs.edit().remove(KEY_COMPARE_IDS_JSON).apply();
    }

    public void clearAllLocalData() {
        prefs.edit().clear().apply();
        notifyCartListeners(new ArrayList<>());
    }

    private List<Long> readOrderedIdList(String prefKey, int limit) {
        String raw = prefs.getString(prefKey, null);
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            Type listType = new TypeToken<List<Long>>() {}.getType();
            List<Long> parsed = gson.fromJson(raw, listType);
            if (parsed == null) return new ArrayList<>();
            List<Long> cleaned = new ArrayList<>();
            for (Long id : parsed) {
                if (id != null && id > 0L && !cleaned.contains(id)) {
                    cleaned.add(id);
                    if (cleaned.size() >= limit) {
                        break;
                    }
                }
            }
            return cleaned;
        } catch (RuntimeException ignored) {
            return new ArrayList<>();
        }
    }
}
