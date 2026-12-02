package com.mayanhvietnam.app.data.repository;

import android.content.Context;
import androidx.annotation.NonNull;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.data.model.CartItem;
import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.model.UsedUnit;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.remote.SupabaseApiService;
import com.mayanhvietnam.app.data.remote.SupabaseClient;
import com.mayanhvietnam.app.data.remote.SupabaseConfig;
import com.mayanhvietnam.app.util.FilterQueryBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import okhttp3.MediaType;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class OrderAdminRepository {
    private final SupabaseApiService api;
    private final SessionManager sessionManager;

    public OrderAdminRepository(Context context) {
        SupabaseClient client = SupabaseClient.getInstance(context);
        this.api = client.getApi();
        this.sessionManager = client.getSessionManager();
    }

    public void placeOrder(String salutation, String customerName, String customerPhone,
                           String customerEmail, String shippingAddress, String note,
                           String paymentMethod, List<CartItem> cartItems,
                           ResultCallback<AuthModels.PlaceOrderResponse> callback) {
        if (cartItems == null || cartItems.isEmpty()) {
            callback.onError("Giỏ hàng trống, không thể đặt hàng.");
            return;
        }
        AuthModels.PlaceOrderRequest req = new AuthModels.PlaceOrderRequest();
        req.salutation = salutation;
        req.customerName = customerName != null ? customerName.trim() : "";
        req.customerPhone = SessionManager.normalizeVietnamPhone(customerPhone);
        req.customerEmail = customerEmail != null ? customerEmail.trim() : "";
        req.shippingAddress = shippingAddress != null ? shippingAddress.trim() : "";
        req.note = note != null ? note.trim() : "";
        req.paymentMethod = paymentMethod;

        List<AuthModels.PlaceOrderItemPayload> payloads = new ArrayList<>();
        for (CartItem ci : cartItems) {
            if (ci == null) continue;
            AuthModels.PlaceOrderItemPayload p = new AuthModels.PlaceOrderItemPayload();
            p.productId = ci.getProductId();
            p.itemType = ci.getItemType();
            p.pricingTier = ci.getPricingTier();
            p.usedUnitId = ci.getUsedUnitId();
            p.variantId = ci.getVariantId();
            p.conditionLabel = ci.getConditionLabel();
            p.giftSummary = ci.getGiftSummary();
            p.quantity = ci.getQuantity();
            payloads.add(p);
        }
        req.items = payloads;

        api.placeOrder(req).enqueue(new Callback<AuthModels.PlaceOrderResponse>() {
            @Override
            public void onResponse(@NonNull Call<AuthModels.PlaceOrderResponse> call,
                                   @NonNull Response<AuthModels.PlaceOrderResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sessionManager.clearCart();
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            "Đặt hàng thất bại. Vui lòng kiểm tra lại tồn kho hoặc thông tin."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthModels.PlaceOrderResponse> call, @NonNull Throwable t) {
                callback.onError("Lỗi kết nối khi đặt hàng: " + t.getMessage());
            }
        });
    }

    public void createVnPayPayment(String orderCode, String paymentAccessToken,
                                   ResultCallback<AuthModels.CreateVnPayPaymentResponse> callback) {
        if (orderCode == null || orderCode.trim().isEmpty()
                || paymentAccessToken == null || !paymentAccessToken.matches("(?i)[a-f0-9]{32}")) {
            callback.onError("Thiếu mã đơn hàng hoặc mã thanh toán hợp lệ.");
            return;
        }
        AuthModels.VnPayPaymentRequest request = new AuthModels.VnPayPaymentRequest(
                orderCode.trim(), paymentAccessToken.trim());
        api.createVnPayPayment(request).enqueue(new Callback<AuthModels.CreateVnPayPaymentResponse>() {
            @Override
            public void onResponse(@NonNull Call<AuthModels.CreateVnPayPaymentResponse> call,
                                   @NonNull Response<AuthModels.CreateVnPayPaymentResponse> response) {
                if (response.isSuccessful() && response.body() != null
                        && response.body().paymentUrl != null && !response.body().paymentUrl.trim().isEmpty()) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            "Không thể tạo liên kết thanh toán VNPay."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthModels.CreateVnPayPaymentResponse> call,
                                  @NonNull Throwable t) {
                callback.onError("Lỗi kết nối khi tạo thanh toán VNPay: " + t.getMessage());
            }
        });
    }

    public void getVnPayPaymentStatus(String orderCode, String paymentAccessToken,
                                     ResultCallback<AuthModels.VnPayPaymentStatusResponse> callback) {
        if (orderCode == null || orderCode.trim().isEmpty()
                || paymentAccessToken == null || !paymentAccessToken.matches("(?i)[a-f0-9]{32}")) {
            callback.onError("Thiếu mã đơn hàng hoặc mã thanh toán hợp lệ.");
            return;
        }
        AuthModels.VnPayPaymentRequest request = new AuthModels.VnPayPaymentRequest(
                orderCode.trim(), paymentAccessToken.trim());
        api.getVnPayPaymentStatus(request).enqueue(new Callback<AuthModels.VnPayPaymentStatusResponse>() {
            @Override
            public void onResponse(@NonNull Call<AuthModels.VnPayPaymentStatusResponse> call,
                                   @NonNull Response<AuthModels.VnPayPaymentStatusResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            "Không thể kiểm tra trạng thái thanh toán."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthModels.VnPayPaymentStatusResponse> call,
                                  @NonNull Throwable t) {
                callback.onError("Lỗi kết nối khi kiểm tra thanh toán: " + t.getMessage());
            }
        });
    }

    public void getCustomerOrders(ResultCallback<List<Order>> callback) {
        String userId = sessionManager.getUserId();
        if (userId == null || userId.isEmpty()) {
            callback.onError("Vui lòng đăng nhập để xem lịch sử đơn hàng.");
            return;
        }
        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("user_id", "eq." + userId);
        api.getOrders("*,order_items(*)", "created_at.desc", filters)
                .enqueue(new Callback<List<Order>>() {
                    @Override
                    public void onResponse(@NonNull Call<List<Order>> call,
                                           @NonNull Response<List<Order>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            callback.onSuccess(response.body());
                        } else {
                            callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                                    "Không tải được lịch sử đơn hàng."));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<List<Order>> call, @NonNull Throwable t) {
                        callback.onError("Lỗi kết nối: " + t.getMessage());
                    }
                });
    }

    public void getAdminDashboardStats(ResultCallback<AuthModels.DashboardStats> callback) {
        api.getAdminDashboardStats().enqueue(new Callback<AuthModels.DashboardStats>() {
            @Override
            public void onResponse(@NonNull Call<AuthModels.DashboardStats> call,
                                   @NonNull Response<AuthModels.DashboardStats> response) {
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            "Không có quyền hoặc lỗi tải thống kê Admin."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<AuthModels.DashboardStats> call, @NonNull Throwable t) {
                callback.onError("Lỗi mạng: " + t.getMessage());
            }
        });
    }

    public void confirmManualDeposit(
            String orderCode,
            ResultCallback<AuthModels.ManualDepositConfirmationResponse> callback
    ) {
        if (orderCode == null || orderCode.trim().isEmpty()) {
            callback.onError("Thiếu mã đơn hàng.");
            return;
        }
        AuthModels.ManualDepositConfirmationRequest request =
                new AuthModels.ManualDepositConfirmationRequest();
        request.orderCode = orderCode.trim();
        api.confirmManualDeposit(request).enqueue(
                new Callback<AuthModels.ManualDepositConfirmationResponse>() {
                    @Override
                    public void onResponse(
                            @NonNull Call<AuthModels.ManualDepositConfirmationResponse> call,
                            @NonNull Response<AuthModels.ManualDepositConfirmationResponse> response
                    ) {
                        if (response.isSuccessful() && response.body() != null) {
                            callback.onSuccess(response.body());
                        } else {
                            callback.onError(AuthRepository.parseSupabaseError(
                                    response.errorBody(), "Không thể xác nhận tiền cọc."));
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<AuthModels.ManualDepositConfirmationResponse> call,
                            @NonNull Throwable t
                    ) {
                        callback.onError("Lỗi kết nối khi xác nhận tiền cọc: " + t.getMessage());
                    }
                });
    }

    public void getAllOrdersForAdmin(String statusFilter, ResultCallback<List<Order>> callback) {
        Map<String, String> filters = new LinkedHashMap<>();
        if (statusFilter != null && !statusFilter.isEmpty() && !"all".equalsIgnoreCase(statusFilter)) {
            filters.put("status", "eq." + statusFilter);
        }
        api.getOrders("*,order_items(*)", "created_at.desc", filters)
                .enqueue(new Callback<List<Order>>() {
                    @Override
                    public void onResponse(@NonNull Call<List<Order>> call,
                                           @NonNull Response<List<Order>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            callback.onSuccess(response.body());
                        } else {
                            callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                                    "Không tải được danh sách đơn hàng."));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<List<Order>> call, @NonNull Throwable t) {
                        callback.onError("Lỗi mạng: " + t.getMessage());
                    }
                });
    }

    public void getOrderById(long orderId, ResultCallback<Order> callback) {
        if (orderId <= 0) {
            callback.onError("Mã đơn hàng không hợp lệ.");
            return;
        }
        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("id", "eq." + orderId);
        api.getOrders("*,order_items(*)", "created_at.desc", filters)
                .enqueue(new Callback<List<Order>>() {
                    @Override
                    public void onResponse(@NonNull Call<List<Order>> call,
                                           @NonNull Response<List<Order>> response) {
                        if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                            callback.onSuccess(response.body().get(0));
                        } else {
                            callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                                    "Không tìm thấy chi tiết đơn hàng."));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<List<Order>> call, @NonNull Throwable t) {
                        callback.onError("Lỗi mạng: " + t.getMessage());
                    }
                });
    }

    public void updateOrderStatus(long orderId, String newStatus, ResultCallback<Order> callback) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("status", newStatus);
        api.updateOrderStatus("eq." + orderId, payload).enqueue(new Callback<List<Order>>() {
            @Override
            public void onResponse(@NonNull Call<List<Order>> call,
                                   @NonNull Response<List<Order>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    callback.onSuccess(response.body().get(0));
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            "Cập nhật trạng thái đơn thất bại."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Order>> call, @NonNull Throwable t) {
                callback.onError("Lỗi mạng: " + t.getMessage());
            }
        });
    }

    public void saveProduct(Long existingProductId, Map<String, Object> payload,
                            ResultCallback<Product> callback) {
        Call<List<Product>> call = (existingProductId == null || existingProductId <= 0)
                ? api.createProduct(payload)
                : api.updateProduct("eq." + existingProductId, payload);

        call.enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(@NonNull Call<List<Product>> call,
                                   @NonNull Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    callback.onSuccess(response.body().get(0));
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            "Lưu sản phẩm thất bại (kiểm tra quyền Admin hoặc mã SKU trùng)."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Product>> call, @NonNull Throwable t) {
                callback.onError("Lỗi mạng: " + t.getMessage());
            }
        });
    }

    public void getAllProductsForAdmin(String searchKeyword, ResultCallback<List<Product>> callback) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("select", "*,brands(id,name,slug),categories(id,name,slug)");
        String clean = FilterQueryBuilder.sanitizePostgRestSearch(searchKeyword);
        if (!clean.isEmpty()) {
            params.put("or", "(name.ilike.*" + clean + "*,sku.ilike.*" + clean + "*)");
        }
        params.put("order", "id.desc");

        api.getProducts(params).enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(@NonNull Call<List<Product>> call,
                                   @NonNull Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    callback.onSuccess(response.body());
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            "Không tải được danh sách sản phẩm quản trị."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Product>> call, @NonNull Throwable t) {
                callback.onError("Lỗi mạng: " + t.getMessage());
            }
        });
    }

    public void softDeleteProduct(long productId, ResultCallback<Boolean> callback) {
        setProductActive(productId, false, callback);
    }

    public void setProductActive(long productId, boolean isActive, ResultCallback<Boolean> callback) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("is_active", isActive);
        api.updateProduct("eq." + productId, payload).enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(@NonNull Call<List<Product>> call,
                                   @NonNull Response<List<Product>> response) {
                if (response.isSuccessful()) {
                    callback.onSuccess(true);
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            isActive ? "Không thể khôi phục sản phẩm." : "Không thể ẩn/xóa sản phẩm."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Product>> call, @NonNull Throwable t) {
                callback.onError("Lỗi mạng: " + t.getMessage());
            }
        });
    }

    public void getAllUsedUnitsForProduct(long productId, ResultCallback<List<UsedUnit>> callback) {
        api.getAllUsedUnitsForProduct("eq." + productId,
                        "*,branches(id,name,city,address,phone,zalo_phone,opening_hours,maps_url)")
                .enqueue(new Callback<List<UsedUnit>>() {
                    @Override
                    public void onResponse(@NonNull Call<List<UsedUnit>> call,
                                           @NonNull Response<List<UsedUnit>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            callback.onSuccess(response.body());
                        } else {
                            callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                                    "Không tải được danh sách máy cũ."));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<List<UsedUnit>> call, @NonNull Throwable t) {
                        callback.onError("Lỗi mạng: " + t.getMessage());
                    }
                });
    }

    public void addUsedUnit(Map<String, Object> payload, ResultCallback<UsedUnit> callback) {
        api.createUsedUnit(payload).enqueue(new Callback<List<UsedUnit>>() {
            @Override
            public void onResponse(@NonNull Call<List<UsedUnit>> call,
                                   @NonNull Response<List<UsedUnit>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    callback.onSuccess(response.body().get(0));
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            "Không thể thêm máy cũ."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<UsedUnit>> call, @NonNull Throwable t) {
                callback.onError("Lỗi mạng: " + t.getMessage());
            }
        });
    }

    public void updateUsedUnit(long usedUnitId, Map<String, Object> updates,
                               ResultCallback<UsedUnit> callback) {
        api.updateUsedUnit("eq." + usedUnitId, updates).enqueue(new Callback<List<UsedUnit>>() {
            @Override
            public void onResponse(@NonNull Call<List<UsedUnit>> call,
                                   @NonNull Response<List<UsedUnit>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    callback.onSuccess(response.body().get(0));
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            "Không thể cập nhật thông tin máy cũ."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<UsedUnit>> call, @NonNull Throwable t) {
                callback.onError("Lỗi mạng: " + t.getMessage());
            }
        });
    }

    public void markUsedUnitUnavailable(long usedUnitId, ResultCallback<Boolean> callback) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("is_available", false);
        api.updateUsedUnit("eq." + usedUnitId, payload).enqueue(new Callback<List<UsedUnit>>() {
            @Override
            public void onResponse(@NonNull Call<List<UsedUnit>> call,
                                   @NonNull Response<List<UsedUnit>> response) {
                if (response.isSuccessful()) {
                    callback.onSuccess(true);
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            "Không thể cập nhật trạng thái máy cũ."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<UsedUnit>> call, @NonNull Throwable t) {
                callback.onError("Lỗi mạng: " + t.getMessage());
            }
        });
    }

    public void uploadImageToStorage(String fileName, byte[] imageBytes, String mimeType,
                                     ResultCallback<String> callback) {
        String safeMime = (mimeType != null && !mimeType.isEmpty()) ? mimeType : "image/jpeg";
        RequestBody body = RequestBody.create(imageBytes, MediaType.parse(safeMime));
        api.uploadProductImage(fileName, safeMime, "true", body).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(@NonNull Call<ResponseBody> call,
                                   @NonNull Response<ResponseBody> response) {
                if (response.isSuccessful()) {
                    String publicUrl = SupabaseConfig.getPublicStorageUrl("product-images", fileName);
                    callback.onSuccess(publicUrl);
                } else {
                    callback.onError(AuthRepository.parseSupabaseError(response.errorBody(),
                            "Tải ảnh lên Supabase Storage thất bại."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<ResponseBody> call, @NonNull Throwable t) {
                callback.onError("Lỗi tải ảnh: " + t.getMessage());
            }
        });
    }
}
