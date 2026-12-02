package com.mayanhvietnam.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.data.model.Order;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Stores guest & device order payment capabilities and encrypted order snapshots
 * protected by Android Keystore AES-GCM (with JVM fallback key for unit testing).
 */
public final class VnPayPaymentSessionStore {

    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String KEY_ALIAS = "com.mayanhvietnam.vnpay.payment-session";
    private static final String PREFERENCES = "vnpay_payment_sessions";
    private static final String KEY_PREFIX = "order_";
    private static final String SNAPSHOT_PREFIX = "snapshot_";
    private static final String KEY_RECENT_ORDER_CODES = "recent_order_codes";
    private static final String MEM_PREFIX = "mem:";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;
    private static final int GCM_IV_BYTES = 12;
    private static final int MAX_RECENT_ORDERS = 30;
    private static final char[] BASE64_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();

    private static volatile SecretKey fallbackMemKey;

    private final SharedPreferences preferences;
    private final Gson gson = new Gson();
    private final SecureRandom secureRandom = new SecureRandom();

    public VnPayPaymentSessionStore(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    private VnPayPaymentSessionStore(SharedPreferences preferences) {
        this.preferences = preferences;
    }

    public static VnPayPaymentSessionStore createForTest(SharedPreferences testPreferences) {
        if (testPreferences == null) {
            throw new IllegalArgumentException("testPreferences must not be null");
        }
        return new VnPayPaymentSessionStore(testPreferences);
    }

    public void save(String orderCode, String accessToken) {
        if (!isValidOrderCode(orderCode) || !isValidAccessToken(accessToken)) return;
        String encrypted = encryptPayload(orderCode, accessToken);
        if (encrypted == null) return;
        SharedPreferences.Editor editor = preferences.edit()
                .putString(KEY_PREFIX + orderCode, encrypted);
        recordRecentOrderCodeInEditor(editor, orderCode);
        editor.apply();
    }

    public String load(String orderCode) {
        if (!isValidOrderCode(orderCode)) return "";
        String encoded = preferences.getString(KEY_PREFIX + orderCode, "");
        String accessToken = decryptPayload(orderCode, encoded);
        return isValidAccessToken(accessToken) ? accessToken : "";
    }

    public void saveOrderSnapshot(Order order) {
        if (order == null || !isValidOrderCode(order.getOrderCode())) {
            return;
        }
        String orderCode = order.getOrderCode();
        if (isValidAccessToken(order.getPaymentAccessToken())) {
            save(orderCode, order.getPaymentAccessToken());
        } else {
            String existingToken = load(orderCode);
            if (!existingToken.isEmpty()) {
                order.setPaymentAccessToken(existingToken);
            }
        }
        String json = gson.toJson(order);
        String encrypted = encryptPayload("snapshot:" + orderCode, json);
        if (encrypted == null) {
            return;
        }
        SharedPreferences.Editor editor = preferences.edit()
                .putString(SNAPSHOT_PREFIX + orderCode, encrypted);
        recordRecentOrderCodeInEditor(editor, orderCode);
        editor.apply();
    }

    public Order loadOrderSnapshot(String orderCode) {
        if (!isValidOrderCode(orderCode)) {
            return null;
        }
        String encoded = preferences.getString(SNAPSHOT_PREFIX + orderCode, "");
        String json = decryptPayload("snapshot:" + orderCode, encoded);
        if (json == null || json.isEmpty()) {
            String token = load(orderCode);
            if (!token.isEmpty()) {
                Order fallback = new Order();
                fallback.setOrderCode(orderCode);
                fallback.setPaymentAccessToken(token);
                fallback.setPaymentMethod("BANK_TRANSFER");
                fallback.setPaymentStatus("pending_vnpay");
                fallback.setStatus("pending");
                return fallback;
            }
            return null;
        }
        try {
            Order order = gson.fromJson(json, Order.class);
            if (order != null) {
                String token = load(orderCode);
                if (!token.isEmpty()) {
                    order.setPaymentAccessToken(token);
                }
            }
            return order;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public void updateFromPaymentStatus(AuthModels.VnPayPaymentStatusResponse statusResp) {
        if (statusResp == null || !isValidOrderCode(statusResp.orderCode)) {
            return;
        }
        Order snapshot = loadOrderSnapshot(statusResp.orderCode);
        if (snapshot == null) {
            snapshot = new Order();
            snapshot.setOrderCode(statusResp.orderCode);
        }
        if (statusResp.paymentMethod != null && !statusResp.paymentMethod.trim().isEmpty()) {
            snapshot.setPaymentMethod(statusResp.paymentMethod.trim());
        }
        if (statusResp.paymentStatus != null && !statusResp.paymentStatus.trim().isEmpty()) {
            snapshot.setPaymentStatus(statusResp.paymentStatus.trim());
        }
        snapshot.setPaymentReviewRequired(statusResp.paymentReviewRequired);
        if (statusResp.status != null && !statusResp.status.trim().isEmpty()) {
            snapshot.setStatus(statusResp.status.trim());
        }
        if (statusResp.totalAmount > 0L) {
            snapshot.setTotalAmount(statusResp.totalAmount);
        }
        if (statusResp.depositAmount > 0L) {
            snapshot.setDepositAmount(statusResp.depositAmount);
        }
        snapshot.setRemainingAmount(statusResp.remainingAmount);
        saveOrderSnapshot(snapshot);
    }

    public List<Order> loadRecentOrders() {
        Set<String> orderedCodes = new LinkedHashSet<>(readRecentOrderCodes());
        Map<String, ?> allEntries = preferences.getAll();
        if (allEntries != null) {
            for (String key : allEntries.keySet()) {
                if (key != null && key.startsWith(KEY_PREFIX)) {
                    String code = key.substring(KEY_PREFIX.length());
                    if (isValidOrderCode(code)) {
                        orderedCodes.add(code);
                    }
                } else if (key != null && key.startsWith(SNAPSHOT_PREFIX)) {
                    String code = key.substring(SNAPSHOT_PREFIX.length());
                    if (isValidOrderCode(code)) {
                        orderedCodes.add(code);
                    }
                }
            }
        }
        List<Order> result = new ArrayList<>();
        for (String code : orderedCodes) {
            Order snapshot = loadOrderSnapshot(code);
            if (snapshot != null && !snapshot.getOrderCode().isEmpty()) {
                result.add(snapshot);
            }
            if (result.size() >= MAX_RECENT_ORDERS) {
                break;
            }
        }
        return result;
    }

    public void clearAll() {
        preferences.edit().clear().apply();
    }

    private List<String> readRecentOrderCodes() {
        String raw = preferences.getString(KEY_RECENT_ORDER_CODES, null);
        if (raw == null || raw.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            Type listType = new TypeToken<List<String>>() {}.getType();
            List<String> parsed = gson.fromJson(raw, listType);
            return parsed != null ? parsed : new ArrayList<>();
        } catch (RuntimeException ignored) {
            return new ArrayList<>();
        }
    }

    private void recordRecentOrderCodeInEditor(SharedPreferences.Editor editor, String orderCode) {
        List<String> existing = readRecentOrderCodes();
        List<String> updated = new ArrayList<>();
        updated.add(orderCode);
        for (String code : existing) {
            if (isValidOrderCode(code) && !orderCode.equals(code)) {
                updated.add(code);
                if (updated.size() >= MAX_RECENT_ORDERS) {
                    break;
                }
            }
        }
        editor.putString(KEY_RECENT_ORDER_CODES, gson.toJson(updated));
    }

    private String encryptPayload(String aadText, String plaintext) {
        try {
            SecretKey keyStoreKey = getOrCreateKeyStoreKey();
            if (keyStoreKey != null) {
                Cipher cipher = Cipher.getInstance(TRANSFORMATION);
                cipher.init(Cipher.ENCRYPT_MODE, keyStoreKey);
                cipher.updateAAD(aadText.getBytes(StandardCharsets.UTF_8));
                byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
                byte[] iv = cipher.getIV();
                if (iv != null && iv.length >= GCM_IV_BYTES) {
                    return packBase64Payload(iv, encrypted);
                }
            }
        } catch (Exception ignored) {
            // Fall through to in-memory AES-GCM key in JVM test environments
        }

        try {
            SecretKey memKey = getOrCreateFallbackMemKey();
            byte[] iv = new byte[GCM_IV_BYTES];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, memKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            cipher.updateAAD(aadText.getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return MEM_PREFIX + packBase64Payload(iv, encrypted);
        } catch (GeneralSecurityException | RuntimeException ignored) {
            return null;
        }
    }

    private String decryptPayload(String aadText, String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            return "";
        }
        boolean useMemKey = encoded.startsWith(MEM_PREFIX);
        String b64 = useMemKey ? encoded.substring(MEM_PREFIX.length()) : encoded;
        try {
            byte[] payload = decodeBase64(b64);
            if (payload == null || payload.length < 2) return "";
            int ivLength = payload[0] & 0xff;
            if (ivLength < GCM_IV_BYTES || payload.length <= 1 + ivLength) return "";
            byte[] iv = Arrays.copyOfRange(payload, 1, 1 + ivLength);
            byte[] ciphertext = Arrays.copyOfRange(payload, 1 + ivLength, payload.length);
            SecretKey key = useMemKey ? getOrCreateFallbackMemKey() : getOrCreateKeyStoreKey();
            if (key == null) return "";
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            cipher.updateAAD(aadText.getBytes(StandardCharsets.UTF_8));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String packBase64Payload(byte[] iv, byte[] encrypted) {
        byte[] payload = new byte[1 + iv.length + encrypted.length];
        payload[0] = (byte) iv.length;
        System.arraycopy(iv, 0, payload, 1, iv.length);
        System.arraycopy(encrypted, 0, payload, 1 + iv.length, encrypted.length);
        return encodeBase64NoWrap(payload);
    }

    private static synchronized SecretKey getOrCreateKeyStoreKey() {
        try {
            KeyStore keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER);
            keyStore.load(null);
            java.security.Key existing = keyStore.getKey(KEY_ALIAS, null);
            if (existing instanceof SecretKey) return (SecretKey) existing;

            KeyGenerator generator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER);
            generator.init(new KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build());
            return generator.generateKey();
        } catch (Exception ignored) {
            return null;
        }
    }

    private static SecretKey getOrCreateFallbackMemKey() throws GeneralSecurityException {
        if (fallbackMemKey == null) {
            synchronized (VnPayPaymentSessionStore.class) {
                if (fallbackMemKey == null) {
                    KeyGenerator keyGen = KeyGenerator.getInstance("AES");
                    keyGen.init(256);
                    fallbackMemKey = keyGen.generateKey();
                }
            }
        }
        return fallbackMemKey;
    }

    static String encodeBase64NoWrap(byte[] data) {
        if (data == null || data.length == 0) return "";
        StringBuilder sb = new StringBuilder(((data.length + 2) / 3) * 4);
        int i = 0;
        while (i < data.length) {
            int b0 = data[i++] & 0xFF;
            int b1 = (i < data.length) ? (data[i++] & 0xFF) : -1;
            int b2 = (i < data.length) ? (data[i++] & 0xFF) : -1;

            sb.append(BASE64_ALPHABET[b0 >>> 2]);
            if (b1 < 0) {
                sb.append(BASE64_ALPHABET[(b0 & 0x03) << 4]);
                sb.append("==");
            } else if (b2 < 0) {
                sb.append(BASE64_ALPHABET[((b0 & 0x03) << 4) | (b1 >>> 4)]);
                sb.append(BASE64_ALPHABET[(b1 & 0x0F) << 2]);
                sb.append('=');
            } else {
                sb.append(BASE64_ALPHABET[((b0 & 0x03) << 4) | (b1 >>> 4)]);
                sb.append(BASE64_ALPHABET[((b1 & 0x0F) << 2) | (b2 >>> 6)]);
                sb.append(BASE64_ALPHABET[b2 & 0x3F]);
            }
        }
        return sb.toString();
    }

    static byte[] decodeBase64(String input) {
        if (input == null || input.isEmpty()) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream((input.length() * 3) / 4);
        int buffer = 0;
        int bits = 0;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') continue;
            if (c == '=') break;
            int val;
            if (c >= 'A' && c <= 'Z') val = c - 'A';
            else if (c >= 'a' && c <= 'z') val = c - 'a' + 26;
            else if (c >= '0' && c <= '9') val = c - '0' + 52;
            else if (c == '+') val = 62;
            else if (c == '/') val = 63;
            else return null;

            buffer = (buffer << 6) | val;
            bits += 6;
            if (bits >= 8) {
                bits -= 8;
                out.write((buffer >> bits) & 0xFF);
            }
        }
        return out.toByteArray();
    }

    public static boolean isValidOrderCode(String value) {
        return value != null && value.matches("[A-Za-z0-9_-]{1,64}");
    }

    public static boolean isValidAccessToken(String value) {
        return value != null && value.matches("(?i)[a-f0-9]{32}");
    }
}
