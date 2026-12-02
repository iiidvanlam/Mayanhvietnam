package com.mayanhvietnam.app.data.remote;

import androidx.annotation.NonNull;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mayanhvietnam.app.data.model.AuthModels;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Tự động đính kèm header chuẩn của Supabase cho mọi request:
 * - apikey: <SUPABASE_ANON_KEY>
 * - Authorization: Bearer <user_access_token> (hoặc anon key nếu là khách vãng lai)
 * - Chủ động kiểm tra hạn JWT (exp) trước khi gửi request để tránh treo cold-start 401
 * - Hỗ trợ tự động refresh access token khi nhận HTTP 401 (thread-safe với double-checked locking)
 * - Tự động fallback sang anon key cho các endpoint danh mục công khai nếu phiên đăng nhập hết hạn hẳn
 */
public class AuthInterceptor implements Interceptor {
    private static final MediaType JSON_MEDIA_TYPE =
            MediaType.get("application/json; charset=utf-8");
    private static final long JWT_EXPIRY_SKEW_SECONDS = 15L;

    public interface SessionTokenStore {
        String getAccessToken();
        String getRefreshToken();
        String getUserId();
        String getEmail();
        void saveAuthSession(String accessToken, String refreshToken, String userId, String email);
        void clearAuthSession();
    }

    private final SessionTokenStore tokenStore;
    private final OkHttpClient refreshClient;
    private final Gson gson = new Gson();
    private final Object refreshLock = new Object();

    public AuthInterceptor(SessionTokenStore tokenStore) {
        this.tokenStore = tokenStore;
        this.refreshClient = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build();
    }

    @NonNull
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        Request original = chain.request();
        String anonKey = SupabaseConfig.getAnonKey();
        boolean hasExplicitAuth = original.header("Authorization") != null;

        String rawToken = tokenStore != null ? tokenStore.getAccessToken() : null;
        String trimmedToken = rawToken != null ? rawToken.trim() : null;
        String usedUserToken = null;
        boolean authEndpoint = isAuthEndpoint(original.url().encodedPath());

        if (!hasExplicitAuth && !authEndpoint && tokenStore != null
                && trimmedToken != null && !trimmedToken.isEmpty()
                && isJwtDefinitelyExpired(trimmedToken, System.currentTimeMillis() / 1000L)) {
            trimmedToken = refreshProactivelyOrFallback(original, anonKey, trimmedToken);
        }

        Request.Builder builder = original.newBuilder()
                .header("apikey", anonKey);

        if (!hasExplicitAuth) {
            if (trimmedToken != null && !trimmedToken.isEmpty()) {
                usedUserToken = trimmedToken;
                builder.header("Authorization", "Bearer " + trimmedToken);
            } else if (anonKey.startsWith("eyJ")) {
                builder.header("Authorization", "Bearer " + anonKey);
            }
        }

        Response response = chain.proceed(builder.build());

        if (response.code() != 401
                || tokenStore == null
                || usedUserToken == null
                || authEndpoint) {
            return response;
        }

        String initialRefreshToken = tokenStore.getRefreshToken();
        if (initialRefreshToken == null || initialRefreshToken.trim().isEmpty()) {
            tokenStore.clearAuthSession();
            if (!hasExplicitAuth && isPublicCatalogRead(original)) {
                return retryWithAnonKey(chain, original, response, anonKey);
            }
            return response;
        }

        String newAccessToken = null;
        boolean sessionCleared;
        synchronized (refreshLock) {
            String currentAccess = tokenStore.getAccessToken();
            currentAccess = currentAccess != null ? currentAccess.trim() : null;

            if (currentAccess != null && !currentAccess.isEmpty()
                    && !currentAccess.equals(usedUserToken)) {
                newAccessToken = currentAccess;
            } else {
                String currentRefresh = tokenStore.getRefreshToken();
                if (currentRefresh == null || currentRefresh.trim().isEmpty()) {
                    tokenStore.clearAuthSession();
                } else {
                    newAccessToken = performTokenRefresh(original, anonKey, currentRefresh.trim());
                }
            }
            String postAccess = tokenStore.getAccessToken();
            sessionCleared = (postAccess == null || postAccess.trim().isEmpty());
        }

        if (newAccessToken != null && !newAccessToken.isEmpty()) {
            response.close();
            Request retryRequest = original.newBuilder()
                    .header("apikey", anonKey)
                    .header("Authorization", "Bearer " + newAccessToken)
                    .build();
            return chain.proceed(retryRequest);
        }

        if (sessionCleared && !hasExplicitAuth && isPublicCatalogRead(original)) {
            return retryWithAnonKey(chain, original, response, anonKey);
        }

        return response;
    }

    private String refreshProactivelyOrFallback(Request original, String anonKey, String expiredToken) {
        synchronized (refreshLock) {
            String currentAccess = tokenStore.getAccessToken();
            currentAccess = currentAccess != null ? currentAccess.trim() : null;
            if (currentAccess == null || currentAccess.isEmpty()) {
                return null;
            }
            if (!currentAccess.equals(expiredToken)
                    && !isJwtDefinitelyExpired(currentAccess, System.currentTimeMillis() / 1000L)) {
                return currentAccess;
            }
            String currentRefresh = tokenStore.getRefreshToken();
            if (currentRefresh == null || currentRefresh.trim().isEmpty()) {
                tokenStore.clearAuthSession();
                return null;
            }
            String refreshed = performTokenRefresh(original, anonKey, currentRefresh.trim());
            if (refreshed != null && !refreshed.isEmpty()) {
                return refreshed;
            }
            String postAccess = tokenStore.getAccessToken();
            if (postAccess == null || postAccess.trim().isEmpty()) {
                return null;
            }
            // Transient refresh failure: let public catalog reads proceed as anon while keeping session
            return isPublicCatalogRead(original) ? null : currentAccess;
        }
    }

    private Response retryWithAnonKey(Chain chain, Request original, Response failedResponse, String anonKey)
            throws IOException {
        failedResponse.close();
        Request.Builder anonBuilder = original.newBuilder()
                .removeHeader("Authorization")
                .header("apikey", anonKey);
        if (anonKey.startsWith("eyJ")) {
            anonBuilder.header("Authorization", "Bearer " + anonKey);
        }
        return chain.proceed(anonBuilder.build());
    }

    static boolean isJwtDefinitelyExpired(String token, long nowEpochSeconds) {
        if (token == null) {
            return false;
        }
        int firstDot = token.indexOf('.');
        if (firstDot <= 0) {
            return false;
        }
        int secondDot = token.indexOf('.', firstDot + 1);
        if (secondDot <= firstDot + 1 || token.indexOf('.', secondDot + 1) != -1) {
            return false;
        }
        String payloadSegment = token.substring(firstDot + 1, secondDot);
        String decodedJson = decodeBase64UrlToUtf8(payloadSegment);
        if (decodedJson == null || decodedJson.isEmpty()) {
            return false;
        }
        try {
            JsonObject obj = JsonParser.parseString(decodedJson).getAsJsonObject();
            if (obj == null || !obj.has("exp") || obj.get("exp").isJsonNull()) {
                return false;
            }
            long exp = obj.get("exp").getAsLong();
            return exp > 0L && (nowEpochSeconds + JWT_EXPIRY_SKEW_SECONDS) >= exp;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static String decodeBase64UrlToUtf8(String segment) {
        if (segment == null || segment.isEmpty()) {
            return null;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream((segment.length() * 3) / 4 + 4);
        int buffer = 0;
        int bitsCollected = 0;
        for (int i = 0; i < segment.length(); i++) {
            char c = segment.charAt(i);
            if (c == '=') {
                break;
            }
            int val = base64UrlCharValue(c);
            if (val < 0) {
                return null;
            }
            buffer = (buffer << 6) | val;
            bitsCollected += 6;
            if (bitsCollected >= 8) {
                bitsCollected -= 8;
                out.write((buffer >> bitsCollected) & 0xFF);
            }
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static int base64UrlCharValue(char c) {
        if (c >= 'A' && c <= 'Z') return c - 'A';
        if (c >= 'a' && c <= 'z') return c - 'a' + 26;
        if (c >= '0' && c <= '9') return c - '0' + 52;
        if (c == '-' || c == '+') return 62;
        if (c == '_' || c == '/') return 63;
        return -1;
    }

    private boolean isPublicCatalogRead(Request request) {
        if (request == null || !"GET".equalsIgnoreCase(request.method())) {
            return false;
        }
        String path = request.url().encodedPath();
        if (path == null) {
            return false;
        }
        return path.endsWith("/rest/v1/products")
                || path.endsWith("/rest/v1/categories")
                || path.endsWith("/rest/v1/brands")
                || path.endsWith("/rest/v1/branches")
                || path.endsWith("/rest/v1/product_variants")
                || path.endsWith("/rest/v1/used_units");
    }

    private String performTokenRefresh(Request original, String anonKey, String refreshToken) {
        HttpUrl refreshUrl = original.url().newBuilder()
                .encodedPath("/auth/v1/token")
                .query("grant_type=refresh_token")
                .fragment(null)
                .build();

        String bodyJson = gson.toJson(new AuthModels.RefreshTokenRequest(refreshToken));
        Request refreshRequest = new Request.Builder()
                .url(refreshUrl)
                .header("apikey", anonKey)
                .header("Content-Type", "application/json")
                .post(RequestBody.create(bodyJson, JSON_MEDIA_TYPE))
                .build();

        try (Response refreshResp = refreshClient.newCall(refreshRequest).execute()) {
            int code = refreshResp.code();
            if (refreshResp.isSuccessful() && refreshResp.body() != null) {
                AuthModels.AuthResponse parsed = gson.fromJson(
                        refreshResp.body().string(), AuthModels.AuthResponse.class);
                if (parsed != null && parsed.accessToken != null
                        && !parsed.accessToken.trim().isEmpty()) {
                    String nextAccess = parsed.accessToken.trim();
                    String nextRefresh = (parsed.refreshToken != null
                            && !parsed.refreshToken.trim().isEmpty())
                            ? parsed.refreshToken.trim()
                            : refreshToken;
                    String uid = (parsed.user != null && parsed.user.id != null
                            && !parsed.user.id.isEmpty())
                            ? parsed.user.id
                            : tokenStore.getUserId();
                    String email = (parsed.user != null && parsed.user.email != null
                            && !parsed.user.email.isEmpty())
                            ? parsed.user.email
                            : tokenStore.getEmail();
                    tokenStore.saveAuthSession(nextAccess, nextRefresh, uid, email);
                    return nextAccess;
                }
                // Empty/malformed 200 payload: preserve session instead of logging out prematurely.
                return null;
            }
            if (code == 400 || code == 401 || code == 403) {
                tokenStore.clearAuthSession();
            }
        } catch (IOException | JsonParseException ignored) {
            return null;
        }
        return null;
    }

    private boolean isAuthEndpoint(String path) {
        if (path == null) {
            return false;
        }
        return path.equals("/auth/v1/token")
                || path.endsWith("/auth/v1/token")
                || path.equals("/auth/v1/signup")
                || path.endsWith("/auth/v1/signup")
                || path.equals("/auth/v1/logout")
                || path.endsWith("/auth/v1/logout");
    }
}
