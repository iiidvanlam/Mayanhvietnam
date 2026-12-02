package com.mayanhvietnam.app.data.remote;

import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.data.model.Branch;
import com.mayanhvietnam.app.data.model.Brand;
import com.mayanhvietnam.app.data.model.Category;
import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.model.ProductVariant;
import com.mayanhvietnam.app.data.model.Profile;
import com.mayanhvietnam.app.data.model.UsedUnit;
import java.util.List;
import java.util.Map;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Headers;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.QueryMap;

public interface SupabaseApiService {

    @POST("auth/v1/signup")
    Call<AuthModels.AuthResponse> signUp(@Body AuthModels.AuthRequest request);

    @POST("auth/v1/token?grant_type=password")
    Call<AuthModels.AuthResponse> signInWithPassword(@Body AuthModels.AuthRequest request);

    @POST("auth/v1/token?grant_type=refresh_token")
    Call<AuthModels.AuthResponse> refreshToken(@Body AuthModels.RefreshTokenRequest request);

    @POST("auth/v1/logout")
    Call<Void> signOut();

    @POST("auth/v1/logout")
    Call<Void> signOut(@Header("Authorization") String authorization);

    @GET("rest/v1/profiles")
    Call<List<Profile>> getProfileById(@Query("id") String eqUserId, @Query("select") String select);

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/profiles")
    Call<List<Profile>> updateProfile(@Query("id") String eqUserId, @Body Map<String, Object> updates);

    @GET("rest/v1/wishlists?select=user_id,product_id&order=created_at.desc")
    Call<List<AuthModels.WishlistRow>> getWishlists(@Query("user_id") String eqUserId);

    @Headers("Prefer: resolution=ignore-duplicates,return=minimal")
    @POST("rest/v1/wishlists?on_conflict=user_id,product_id")
    Call<Void> upsertWishlistItems(@Body List<AuthModels.WishlistRow> rows);

    @DELETE("rest/v1/wishlists")
    Call<Void> deleteWishlistItem(
            @Query("user_id") String eqUserId,
            @Query("product_id") String eqProductId
    );

    @DELETE("rest/v1/wishlists")
    Call<Void> clearUserWishlists(@Query("user_id") String eqUserId);

    @GET("rest/v1/categories?is_active=eq.true&order=sort_order.asc,id.asc")
    Call<List<Category>> getCategories();

    @GET("rest/v1/brands?is_active=eq.true&order=sort_order.asc,id.asc")
    Call<List<Brand>> getBrands();

    @GET("rest/v1/branches?is_active=eq.true&order=sort_order.asc,id.asc")
    Call<List<Branch>> getBranches();

    @GET("rest/v1/products")
    Call<List<Product>> getProducts(@QueryMap Map<String, String> filters);

    @GET("rest/v1/products")
    Call<List<Product>> getProductById(
            @Query("id") String eqProductId,
            @Query("select") String select
    );

    @GET("rest/v1/product_variants?order=sort_order.asc,id.asc")
    Call<List<ProductVariant>> getProductVariants(@Query("product_id") String eqProductId);

    @GET("rest/v1/used_units?order=price.asc")
    Call<List<UsedUnit>> getUsedUnits(
            @Query("product_id") String eqProductId,
            @Query("is_available") String eqAvailable,
            @Query("select") String select
    );

    @GET("rest/v1/used_units?order=created_at.desc")
    Call<List<UsedUnit>> getAllUsedUnitsForProduct(
            @Query("product_id") String eqProductId,
            @Query("select") String select
    );

    @POST("rest/v1/rpc/place_order")
    Call<AuthModels.PlaceOrderResponse> placeOrder(@Body AuthModels.PlaceOrderRequest request);

    @POST("functions/v1/vnpay-create")
    Call<AuthModels.CreateVnPayPaymentResponse> createVnPayPayment(
            @Body AuthModels.VnPayPaymentRequest request
    );

    @POST("functions/v1/vnpay-status")
    Call<AuthModels.VnPayPaymentStatusResponse> getVnPayPaymentStatus(
            @Body AuthModels.VnPayPaymentRequest request
    );

    @GET("rest/v1/orders")
    Call<List<Order>> getOrders(
            @Query("select") String select,
            @Query("order") String orderBy,
            @QueryMap Map<String, String> filters
    );

    @POST("rest/v1/rpc/get_admin_dashboard_stats")
    Call<AuthModels.DashboardStats> getAdminDashboardStats();

    @POST("rest/v1/rpc/admin_confirm_manual_deposit")
    Call<AuthModels.ManualDepositConfirmationResponse> confirmManualDeposit(
            @Body AuthModels.ManualDepositConfirmationRequest request
    );

    @Headers("Prefer: return=representation")
    @POST("rest/v1/products")
    Call<List<Product>> createProduct(@Body Map<String, Object> productPayload);

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/products")
    Call<List<Product>> updateProduct(
            @Query("id") String eqProductId,
            @Body Map<String, Object> productPayload
    );

    @Headers("Prefer: return=representation")
    @POST("rest/v1/used_units")
    Call<List<UsedUnit>> createUsedUnit(@Body Map<String, Object> usedUnitPayload);

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/used_units")
    Call<List<UsedUnit>> updateUsedUnit(
            @Query("id") String eqUsedUnitId,
            @Body Map<String, Object> updates
    );

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/orders")
    Call<List<Order>> updateOrderStatus(
            @Query("id") String eqOrderId,
            @Body Map<String, Object> statusPayload
    );

    @POST("storage/v1/object/product-images/{fileName}")
    Call<ResponseBody> uploadProductImage(
            @Path("fileName") String fileName,
            @Header("Content-Type") String mimeType,
            @Header("x-upsert") String upsert,
            @Body RequestBody imageBytes
    );
}
