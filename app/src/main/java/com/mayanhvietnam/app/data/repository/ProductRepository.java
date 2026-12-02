package com.mayanhvietnam.app.data.repository;

import android.content.Context;
import androidx.annotation.NonNull;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.data.model.Branch;
import com.mayanhvietnam.app.data.model.Brand;
import com.mayanhvietnam.app.data.model.Category;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.model.ProductVariant;
import com.mayanhvietnam.app.data.model.UsedUnit;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.remote.SupabaseApiService;
import com.mayanhvietnam.app.data.remote.SupabaseClient;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProductRepository {
    private final SupabaseApiService api;
    private final SessionManager sessionManager;

    public ProductRepository(Context context) {
        SupabaseClient client = SupabaseClient.getInstance(context);
        this.api = client.getApi();
        this.sessionManager = client.getSessionManager();
    }

    public void getCategories(ResultCallback<List<Category>> callback) {
        api.getCategories().enqueue(wrapListCallback(callback, "Không tải được danh mục."));
    }

    public void getBrands(ResultCallback<List<Brand>> callback) {
        api.getBrands().enqueue(wrapListCallback(callback, "Không tải được danh sách hãng."));
    }

    public void getBranches(ResultCallback<List<Branch>> callback) {
        api.getBranches().enqueue(wrapListCallback(callback, "Không tải được hệ thống chi nhánh."));
    }

    public void getProducts(Map<String, String> queryParams, ResultCallback<List<Product>> callback) {
        api.getProducts(queryParams).enqueue(wrapListCallback(callback, "Không tải được danh sách sản phẩm."));
    }

    public void getAllActiveCatalogProducts(ResultCallback<List<Product>> callback) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("select", "*,brands(id,name,slug),categories(id,name,slug)");
        params.put("is_active", "eq.true");
        params.put("order", "is_featured.desc,id.asc");
        getProducts(params, callback);
    }

    public void getFlashSaleProducts(ResultCallback<List<Product>> callback) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("select", "*,brands(id,name,slug),categories(id,name,slug)");
        params.put("is_active", "eq.true");
        params.put("is_flash_sale", "eq.true");
        params.put("order", "official_price.desc");
        getProducts(params, callback);
    }

    public void getProductsByIds(Set<Long> ids, ResultCallback<List<Product>> callback) {
        if (ids == null || ids.isEmpty()) {
            callback.onSuccess(Collections.emptyList());
            return;
        }
        StringBuilder sb = new StringBuilder("in.(");
        int i = 0;
        for (Long id : ids) {
            if (i++ > 0) sb.append(",");
            sb.append(id);
        }
        sb.append(")");
        Map<String, String> params = new LinkedHashMap<>();
        params.put("select", "*,brands(id,name,slug),categories(id,name,slug)");
        params.put("id", sb.toString());
        getProducts(params, callback);
    }

    public void getProductsByOrderedIds(List<Long> orderedIds, ResultCallback<List<Product>> callback) {
        if (orderedIds == null || orderedIds.isEmpty()) {
            callback.onSuccess(Collections.emptyList());
            return;
        }
        Set<Long> uniqueIds = new LinkedHashSet<>(orderedIds);
        getProductsByIds(uniqueIds, new ResultCallback<List<Product>>() {
            @Override
            public void onSuccess(List<Product> data) {
                Map<Long, Product> byId = new HashMap<>();
                if (data != null) {
                    for (Product p : data) {
                        if (p != null) byId.put(p.getId(), p);
                    }
                }
                List<Product> ordered = new ArrayList<>();
                for (Long id : orderedIds) {
                    Product p = byId.get(id);
                    if (p != null) {
                        ordered.add(p);
                    }
                }
                callback.onSuccess(ordered);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public boolean toggleWishlistWithCloudSync(long productId) {
        boolean added = sessionManager.toggleWishlist(productId);
        if (sessionManager.isLoggedIn()) {
            String userId = sessionManager.getUserId();
            if (userId != null && !userId.isEmpty() && productId > 0L) {
                if (added) {
                    List<AuthModels.WishlistRow> rows = Collections.singletonList(
                            new AuthModels.WishlistRow(userId, productId));
                    api.upsertWishlistItems(rows).enqueue(noopVoidCallback());
                } else {
                    api.deleteWishlistItem("eq." + userId, "eq." + productId)
                            .enqueue(noopVoidCallback());
                }
            }
        }
        return added;
    }

    public void syncCloudWishlist(ResultCallback<Set<Long>> callback) {
        if (!sessionManager.isLoggedIn()) {
            if (callback != null) {
                callback.onSuccess(sessionManager.getWishlistIds());
            }
            return;
        }
        String userId = sessionManager.getUserId();
        if (userId == null || userId.isEmpty()) {
            if (callback != null) {
                callback.onSuccess(sessionManager.getWishlistIds());
            }
            return;
        }
        Set<Long> localBefore = sessionManager.getWishlistIds();
        api.getWishlists("eq." + userId).enqueue(new Callback<List<AuthModels.WishlistRow>>() {
            @Override
            public void onResponse(@NonNull Call<List<AuthModels.WishlistRow>> call,
                                   @NonNull Response<List<AuthModels.WishlistRow>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    if (callback != null) {
                        callback.onSuccess(localBefore);
                    }
                    return;
                }
                Set<Long> remoteIds = new HashSet<>();
                for (AuthModels.WishlistRow row : response.body()) {
                    if (row != null && row.productId > 0L) {
                        remoteIds.add(row.productId);
                    }
                }
                Set<Long> merged = sessionManager.mergeRemoteWishlistIds(remoteIds);
                List<AuthModels.WishlistRow> missingOnServer = new ArrayList<>();
                for (Long localId : localBefore) {
                    if (localId != null && localId > 0L && !remoteIds.contains(localId)) {
                        missingOnServer.add(new AuthModels.WishlistRow(userId, localId));
                    }
                }
                if (!missingOnServer.isEmpty()) {
                    api.upsertWishlistItems(missingOnServer).enqueue(noopVoidCallback());
                }
                if (callback != null) {
                    callback.onSuccess(merged);
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<AuthModels.WishlistRow>> call, @NonNull Throwable t) {
                if (callback != null) {
                    callback.onSuccess(localBefore);
                }
            }
        });
    }

    public void clearCloudWishlist() {
        sessionManager.clearWishlist();
        if (sessionManager.isLoggedIn()) {
            String userId = sessionManager.getUserId();
            if (userId != null && !userId.isEmpty()) {
                api.clearUserWishlists("eq." + userId).enqueue(noopVoidCallback());
            }
        }
    }

    private Callback<Void> noopVoidCallback() {
        return new Callback<Void>() {
            @Override
            public void onResponse(@NonNull Call<Void> call, @NonNull Response<Void> response) {}

            @Override
            public void onFailure(@NonNull Call<Void> call, @NonNull Throwable t) {}
        };
    }

    public void getProductDetail(long productId, ResultCallback<Product> callback) {
        api.getProductById("eq." + productId, "*,brands(id,name,slug),categories(id,name,slug)")
                .enqueue(new Callback<List<Product>>() {
                    @Override
                    public void onResponse(@NonNull Call<List<Product>> call,
                                           @NonNull Response<List<Product>> response) {
                        if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                            callback.onSuccess(response.body().get(0));
                        } else {
                            callback.onError("Không tìm thấy thông tin sản phẩm.");
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<List<Product>> call, @NonNull Throwable t) {
                        callback.onError("Lỗi kết nối: " + t.getMessage());
                    }
                });
    }

    public void getProductVariants(long productId, ResultCallback<List<ProductVariant>> callback) {
        api.getProductVariants("eq." + productId)
                .enqueue(wrapListCallback(callback, "Không tải được biến thể sản phẩm."));
    }

    public void getAvailableUsedUnits(long productId, ResultCallback<List<UsedUnit>> callback) {
        api.getUsedUnits("eq." + productId, "eq.true", "*,branches(id,name,city,address,phone,zalo_phone,opening_hours,maps_url)")
                .enqueue(wrapListCallback(callback, "Không tải được danh sách máy cũ."));
    }

    private <T> Callback<List<T>> wrapListCallback(ResultCallback<List<T>> callback, String defaultErr) {
        return new Callback<List<T>>() {
            @Override
            public void onResponse(@NonNull Call<List<T>> call, @NonNull Response<List<T>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(), defaultErr));
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<T>> call, @NonNull Throwable t) {
                callback.onError("Lỗi kết nối: " + t.getMessage());
            }
        };
    }
}
