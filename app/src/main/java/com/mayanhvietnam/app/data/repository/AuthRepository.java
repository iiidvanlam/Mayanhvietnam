package com.mayanhvietnam.app.data.repository;

import android.content.Context;
import androidx.annotation.NonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.data.model.Profile;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.remote.SupabaseApiService;
import com.mayanhvietnam.app.data.remote.SupabaseClient;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AuthRepository {
    private final SupabaseApiService api;
    private final SessionManager sessionManager;

    public AuthRepository(Context context) {
        SupabaseClient client = SupabaseClient.getInstance(context);
        this.api = client.getApi();
        this.sessionManager = client.getSessionManager();
    }

    public void signIn(String email, String password, ResultCallback<Profile> callback) {
        String safeEmail = email != null ? email.trim() : "";
        if (safeEmail.isEmpty() || password == null || password.isEmpty()) {
            callback.onError("Vui lòng nhập đầy đủ email và mật khẩu.");
            return;
        }
        AuthModels.AuthRequest req = new AuthModels.AuthRequest(safeEmail, password, null);
        api.signInWithPassword(req).enqueue(new Callback<AuthModels.AuthResponse>() {
            @Override
            public void onResponse(@NonNull Call<AuthModels.AuthResponse> call,
                                   @NonNull Response<AuthModels.AuthResponse> response) {
                if (response.isSuccessful() && response.body() != null && response.body().user != null) {
                    AuthModels.AuthResponse body = response.body();
                    sessionManager.saveAuthSession(
                            body.accessToken,
                            body.refreshToken,
                            body.user.id,
                            body.user.email
                    );
                    fetchCurrentProfile(callback);
                } else {
                    callback.onError(parseSupabaseError(response.errorBody(), "Email hoặc mật khẩu không đúng."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthModels.AuthResponse> call, @NonNull Throwable t) {
                callback.onError("Lỗi kết nối mạng: " + t.getMessage());
            }
        });
    }

    public void signUp(String email, String password, String fullName, String phone,
                       ResultCallback<Profile> callback) {
        String safeEmail = email != null ? email.trim() : "";
        String safeName = fullName != null ? fullName.trim() : "";
        String normalizedPhone = SessionManager.normalizeVietnamPhone(phone);
        if (safeEmail.isEmpty() || password == null || password.isEmpty()) {
            callback.onError("Vui lòng nhập đầy đủ email và mật khẩu.");
            return;
        }

        Map<String, String> meta = new HashMap<>();
        meta.put("full_name", safeName);
        meta.put("phone", normalizedPhone);

        AuthModels.AuthRequest req = new AuthModels.AuthRequest(safeEmail, password, meta);
        api.signUp(req).enqueue(new Callback<AuthModels.AuthResponse>() {
            @Override
            public void onResponse(@NonNull Call<AuthModels.AuthResponse> call,
                                   @NonNull Response<AuthModels.AuthResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    AuthModels.AuthResponse body = response.body();
                    if (body.accessToken != null && !body.accessToken.isEmpty() && body.user != null) {
                        sessionManager.saveAuthSession(
                                body.accessToken,
                                body.refreshToken,
                                body.user.id,
                                body.user.email
                        );
                        updateProfileInfo(safeName, normalizedPhone, "Anh", "", callback);
                    } else {
                        signIn(safeEmail, password, callback);
                    }
                } else {
                    callback.onError(parseSupabaseError(response.errorBody(), "Không thể đăng ký tài khoản."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthModels.AuthResponse> call, @NonNull Throwable t) {
                callback.onError("Lỗi kết nối mạng: " + t.getMessage());
            }
        });
    }

    public void fetchCurrentProfile(ResultCallback<Profile> callback) {
        String userId = sessionManager.getUserId();
        if (userId == null || userId.isEmpty()) {
            callback.onError("Chưa đăng nhập.");
            return;
        }
        api.getProfileById("eq." + userId, "*").enqueue(new Callback<List<Profile>>() {
            @Override
            public void onResponse(@NonNull Call<List<Profile>> call,
                                   @NonNull Response<List<Profile>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    if (!response.body().isEmpty()) {
                        Profile profile = response.body().get(0);
                        sessionManager.saveProfile(profile);
                        callback.onSuccess(profile);
                    } else {
                        Profile cached = sessionManager.getProfile();
                        if (cached != null && userId.equals(cached.getId())) {
                            callback.onSuccess(cached);
                        } else {
                            Profile fallback = new Profile();
                            fallback.setId(userId);
                            fallback.setEmail(sessionManager.getEmail());
                            fallback.setFullName(sessionManager.getEmail());
                            fallback.setRole("customer");
                            sessionManager.saveProfile(fallback);
                            callback.onSuccess(fallback);
                        }
                    }
                } else {
                    callback.onError(parseSupabaseError(response.errorBody(),
                            "Không tải được thông tin tài khoản."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Profile>> call, @NonNull Throwable t) {
                callback.onError("Không tải được hồ sơ: " + t.getMessage());
            }
        });
    }

    public void updateProfileInfo(String fullName, String phone, String salutation,
                                  String defaultAddress, ResultCallback<Profile> callback) {
        String userId = sessionManager.getUserId();
        if (userId == null || userId.isEmpty()) {
            callback.onError("Bạn cần đăng nhập trước.");
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put("full_name", fullName != null ? fullName.trim() : "");
        updates.put("phone", SessionManager.normalizeVietnamPhone(phone));
        updates.put("salutation", ("Chị".equals(salutation)) ? "Chị" : "Anh");
        updates.put("default_address", defaultAddress != null ? defaultAddress.trim() : "");

        api.updateProfile("eq." + userId, updates).enqueue(new Callback<List<Profile>>() {
            @Override
            public void onResponse(@NonNull Call<List<Profile>> call,
                                   @NonNull Response<List<Profile>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    Profile updated = response.body().get(0);
                    sessionManager.saveProfile(updated);
                    callback.onSuccess(updated);
                } else {
                    callback.onError(parseSupabaseError(response.errorBody(),
                            "Không thể cập nhật thông tin tài khoản."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Profile>> call, @NonNull Throwable t) {
                callback.onError("Lỗi cập nhật thông tin: " + t.getMessage());
            }
        });
    }

    public void signOut() {
        String token = sessionManager.getAccessToken();
        Call<Void> call = (token != null && !token.trim().isEmpty())
                ? api.signOut("Bearer " + token.trim())
                : api.signOut();
        call.enqueue(new Callback<Void>() {
            @Override
            public void onResponse(@NonNull Call<Void> call, @NonNull Response<Void> response) {}
            @Override
            public void onFailure(@NonNull Call<Void> call, @NonNull Throwable t) {}
        });
        sessionManager.clearAuthSession();
    }

    public static String parseSupabaseError(ResponseBody errorBody, String fallback) {
        if (errorBody == null) return fallback;
        try {
            String raw = errorBody.string();
            JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
            if (obj.has("msg") && !obj.get("msg").isJsonNull()) {
                return obj.get("msg").getAsString();
            }
            if (obj.has("error_description") && !obj.get("error_description").isJsonNull()) {
                return obj.get("error_description").getAsString();
            }
            if (obj.has("message") && !obj.get("message").isJsonNull()) {
                return obj.get("message").getAsString();
            }
            if (obj.has("error") && !obj.get("error").isJsonNull() && obj.get("error").isJsonPrimitive()) {
                String err = obj.get("error").getAsString().trim();
                if (!err.isEmpty()) return err;
            }
            return fallback;
        } catch (Exception e) {
            return fallback;
        }
    }
}
