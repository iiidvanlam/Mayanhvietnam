package com.mayanhvietnam.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.mayanhvietnam.app.data.model.AuthModels;
import com.mayanhvietnam.app.data.model.Branch;
import com.mayanhvietnam.app.data.model.Order;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.model.UsedUnit;
import com.mayanhvietnam.app.data.remote.AuthInterceptor;
import com.mayanhvietnam.app.data.remote.SupabaseApiService;
import com.mayanhvietnam.app.util.FilterQueryBuilder;
import java.util.List;
import java.util.Map;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class SupabaseApiParsingTest {

    private MockWebServer mockWebServer;
    private SupabaseApiService apiService;

    @Before
    public void setUp() throws Exception {
        mockWebServer = new MockWebServer();
        mockWebServer.start();

        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(new AuthInterceptor(null))
                .build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(mockWebServer.url("/"))
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        apiService = retrofit.create(SupabaseApiService.class);
    }

    @After
    public void tearDown() throws Exception {
        mockWebServer.shutdown();
    }

    @Test
    public void getProducts_parsesPostgRestJsonAndAttachesSupabaseHeaders() throws Exception {
        String mockJson = "[{"
                + "\"id\": 1,"
                + "\"sku\": \"SN-A7M4-BODY\","
                + "\"name\": \"Máy ảnh Sony Alpha A7 Mark IV\","
                + "\"category_id\": 11,"
                + "\"brand_id\": 1,"
                + "\"product_type\": \"camera\","
                + "\"sub_type\": \"Mirrorless\","
                + "\"official_price\": 47010000,"
                + "\"original_price\": 47500000,"
                + "\"import_price\": 43900000,"
                + "\"cash_discount\": 490000,"
                + "\"stock_quantity\": 8,"
                + "\"used_count\": 2,"
                + "\"min_used_price\": 35900000,"
                + "\"promo_gifts\": [\"Tặng thẻ nhớ 64GB\", \"Tặng túi Sony\"],"
                + "\"highlight_specs\": [\"Cảm biến 33MP\", \"Quay 4K 60p\"],"
                + "\"specs_json\": {\"Ngàm ống kính\": \"Sony E-mount\", \"Trọng lượng\": \"658g\"},"
                + "\"source_url\": \"https://mayanhvietnam.com/san-pham/sony-a7m4\","
                + "\"video_review_url\": \"https://www.youtube.com/watch?v=zerSHqKWhYQ\","
                + "\"brands\": {\"id\": 1, \"name\": \"Sony\", \"slug\": \"sony\"},"
                + "\"categories\": {\"id\": 11, \"name\": \"Máy ảnh Mirrorless\", \"slug\": \"may-anh-mirrorless\", \"image_url\": \"https://example.com/cat.webp\"}"
                + "}]";

        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(mockJson));

        Map<String, String> query = FilterQueryBuilder.buildProductQuery(
                null, "camera", null, null, null, 0L, 0L,
                FilterQueryBuilder.CONDITION_ALL, FilterQueryBuilder.SORT_DEFAULT);

        Response<List<Product>> response = apiService.getProducts(query).execute();
        assertTrue(response.isSuccessful());
        assertNotNull(response.body());
        assertEquals(1, response.body().size());

        Product p = response.body().get(0);
        assertEquals(1L, p.getId());
        assertEquals("SN-A7M4-BODY", p.getSku());
        assertEquals(46_520_000L, p.getFinalOfficialPrice());
        assertEquals(43_410_000L, p.getFinalImportPrice());
        assertEquals("Sony", p.getBrandName());
        assertEquals(2, p.getPromoGifts().size());
        assertEquals("Sony E-mount", p.getSpecsJson().get("Ngàm ống kính"));
        assertEquals("https://mayanhvietnam.com/san-pham/sony-a7m4", p.getSourceUrl());
        assertEquals("https://www.youtube.com/watch?v=zerSHqKWhYQ", p.getVideoReviewUrl());
        assertEquals("https://example.com/cat.webp", p.getCategory().getImageUrl());

        RecordedRequest recorded = mockWebServer.takeRequest();
        assertNotNull(recorded.getHeader("apikey"));
        assertTrue(recorded.getHeader("apikey").length() > 10);
    }

    @Test
    public void getUsedUnits_and_placeOrder_parsesCorrectly() throws Exception {
        String usedJson = "[{"
                + "\"id\": 1,"
                + "\"product_id\": 1,"
                + "\"branch_id\": 1,"
                + "\"condition_grade\": \"Like new\","
                + "\"shutter_count\": \"~2.800 shots\","
                + "\"price\": 39500000,"
                + "\"warranty_months\": 12,"
                + "\"is_available\": true,"
                + "\"branches\": {\"id\": 1, \"name\": \"CN TP. Hồ Chí Minh\", \"phone\": \"0900000001\"}"
                + "}]";

        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(usedJson));

        Response<List<UsedUnit>> usedResp = apiService.getUsedUnits("eq.1", "eq.true", "*").execute();
        assertTrue(usedResp.isSuccessful());
        assertNotNull(usedResp.body());
        assertEquals("CN TP. Hồ Chí Minh", usedResp.body().get(0).getBranchName());
        assertEquals(39_500_000L, usedResp.body().get(0).getPrice());

        String orderRpcJson = "{"
                + "\"order_id\": 101,"
                + "\"order_code\": \"MAVN-20261123-A1B2C\","
                + "\"subtotal\": 47010000,"
                + "\"discount_total\": 490000,"
                + "\"total_amount\": 46520000,"
                + "\"deposit_amount\": 5000000,"
                + "\"remaining_amount\": 41520000,"
                + "\"payment_method\": \"VNPAY\","
                + "\"payment_status\": \"pending_vnpay\","
                + "\"vnpay_txn_ref\": \"MAVN20261123A1B2C\","
                + "\"payment_access_token\": \"00112233445566778899aabbccddeeff\","
                + "\"status\": \"pending\""
                + "}";

        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(orderRpcJson));

        AuthModels.PlaceOrderRequest req = new AuthModels.PlaceOrderRequest();
        req.customerName = "Nguyễn Văn A";
        req.customerPhone = "0900000001";
        req.paymentMethod = "VNPAY";
        AuthModels.PlaceOrderItemPayload itemPayload = new AuthModels.PlaceOrderItemPayload();
        itemPayload.productId = 1L;
        itemPayload.variantId = 12L;
        itemPayload.itemType = "new";
        itemPayload.pricingTier = "official";
        itemPayload.quantity = 1;
        req.items = java.util.Collections.singletonList(itemPayload);

        Response<AuthModels.PlaceOrderResponse> orderResp = apiService.placeOrder(req).execute();
        assertTrue(orderResp.isSuccessful());
        assertNotNull(orderResp.body());
        assertEquals("MAVN-20261123-A1B2C", orderResp.body().orderCode);
        assertEquals(46_520_000L, orderResp.body().totalAmount);
        assertEquals(5_000_000L, orderResp.body().depositAmount);
        assertEquals(41_520_000L, orderResp.body().remainingAmount);
        assertEquals("VNPAY", orderResp.body().paymentMethod);
        assertEquals("pending_vnpay", orderResp.body().paymentStatus);
        assertEquals("MAVN20261123A1B2C", orderResp.body().vnpayTxnRef);
        assertEquals("00112233445566778899aabbccddeeff", orderResp.body().paymentAccessToken);

        mockWebServer.takeRequest(); // consume getUsedUnits
        RecordedRequest placeOrderReq = mockWebServer.takeRequest();
        String reqBody = placeOrderReq.getBody().readUtf8();
        assertTrue(reqBody.contains("\"variant_id\":12"));
    }

    @Test
    public void vnpayFunctions_createPaymentAndCheckStatusUseOrderAccessToken() throws Exception {
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("{\"payment_url\":\"https://sandbox.vnpayment.vn/pay?token=redacted\","
                        + "\"vnpay_txn_ref\":\"MAVN20261126XYZ12\"}"));

        AuthModels.VnPayPaymentRequest paymentRequest = new AuthModels.VnPayPaymentRequest(
                "MAVN-20261126-XYZ12", "00112233445566778899aabbccddeeff");
        Response<AuthModels.CreateVnPayPaymentResponse> paymentResponse =
                apiService.createVnPayPayment(paymentRequest).execute();
        assertTrue(paymentResponse.isSuccessful());
        assertNotNull(paymentResponse.body());
        assertEquals("https://sandbox.vnpayment.vn/pay?token=redacted", paymentResponse.body().paymentUrl);
        assertEquals("MAVN20261126XYZ12", paymentResponse.body().vnpayTxnRef);

        RecordedRequest createRequest = mockWebServer.takeRequest();
        assertEquals("/functions/v1/vnpay-create", createRequest.getPath());
        String createBody = createRequest.getBody().readUtf8();
        assertTrue(createBody.contains("\"order_code\":\"MAVN-20261126-XYZ12\""));
        assertTrue(createBody.contains("\"payment_access_token\":\"00112233445566778899aabbccddeeff\""));

        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("{\"order_code\":\"MAVN-20261126-XYZ12\","
                        + "\"payment_method\":\"BANK_TRANSFER\","
                        + "\"payment_status\":\"deposit_paid\","
                        + "\"payment_review_required\":true,"
                        + "\"status\":\"confirmed\","
                        + "\"deposit_amount\":5000000,"
                        + "\"remaining_amount\":41520000}"));

        Response<AuthModels.VnPayPaymentStatusResponse> resp =
                apiService.getVnPayPaymentStatus(paymentRequest).execute();
        assertTrue(resp.isSuccessful());
        assertNotNull(resp.body());
        assertEquals("MAVN-20261126-XYZ12", resp.body().orderCode);
        assertEquals("BANK_TRANSFER", resp.body().paymentMethod);
        assertEquals("deposit_paid", resp.body().paymentStatus);
        assertTrue(resp.body().paymentReviewRequired);
        assertEquals("confirmed", resp.body().status);
        assertEquals(5_000_000L, resp.body().depositAmount);
        assertEquals(41_520_000L, resp.body().remainingAmount);
        RecordedRequest statusRequest = mockWebServer.takeRequest();
        assertEquals("/functions/v1/vnpay-status", statusRequest.getPath());

        String ordersJson = "[{"
                + "\"id\": 99,"
                + "\"order_code\": \"MAVN-20261126-XYZ12\","
                + "\"payment_method\": \"VNPAY\","
                + "\"deposit_amount\": 5000000,"
                + "\"remaining_amount\": 41520000,"
                + "\"payment_status\": \"deposit_paid\","
                + "\"payment_access_token\": \"aabbccddeeff00112233445566778899\","
                + "\"vnpay_txn_ref\": \"MAVN20261126XYZ12\","
                + "\"vnpay_transaction_no\": \"14455999\","
                + "\"paid_at\": \"2026-11-26T10:15:00+00:00\","
                + "\"total_amount\": 46520000,"
                + "\"status\": \"confirmed\""
                + "}]";

        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody(ordersJson));

        Response<List<Order>> orderListResp = apiService.getOrders("*", "created_at.desc", java.util.Collections.emptyMap()).execute();
        assertTrue(orderListResp.isSuccessful());
        assertNotNull(orderListResp.body());
        Order order = orderListResp.body().get(0);
        assertTrue(order.isVnPay());
        assertTrue(order.hasDeposit());
        assertEquals(5_000_000L, order.getDepositAmount());
        assertEquals(41_520_000L, order.getRemainingAmount());
        assertEquals("deposit_paid", order.getPaymentStatus());
        assertEquals("aabbccddeeff00112233445566778899", order.getPaymentAccessToken());
        assertEquals("MAVN20261126XYZ12", order.getVnpayTxnRef());
        assertEquals("14455999", order.getVnpayTransactionNo());
        assertEquals("2026-11-26T10:15:00+00:00", order.getPaidAt());
        assertEquals("Cổng thanh toán VNPay", order.getPaymentMethodDisplay());
        assertEquals("Đã thanh toán cọc", order.getPaymentStatusDisplay());

        Order bankOrder = new Order();
        bankOrder.setPaymentMethod("BANK_TRANSFER");
        assertTrue(bankOrder.isVnPay());

        Branch fallbackBranch = new Branch();
        assertEquals("0900000001", fallbackBranch.getPhone());
        assertEquals("0900000001", fallbackBranch.getZaloPhone());
        assertTrue(com.mayanhvietnam.app.ui.account.BranchAdapter.isPlaceholderPhone("0900000001"));
        assertTrue(com.mayanhvietnam.app.ui.account.BranchAdapter.isPlaceholderPhone("0900 000 005"));
        org.junit.Assert.assertFalse(com.mayanhvietnam.app.ui.account.BranchAdapter.isPlaceholderPhone("0937148222"));
    }

    @Test
    public void parseSupabaseError_readsErrorKeyFromEdgeFunctions() {
        okhttp3.ResponseBody body = okhttp3.ResponseBody.create(
                "{\"error\":\"Cổng VNPay chưa được cấu hình\"}",
                okhttp3.MediaType.get("application/json"));
        assertEquals("Cổng VNPay chưa được cấu hình",
                com.mayanhvietnam.app.data.repository.AuthRepository.parseSupabaseError(body, "fallback"));
    }

    @Test
    public void wishlistsEndpoints_parseAndSendConflictIgnoreHeaders() throws Exception {
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "application/json")
                .setBody("[{\"user_id\":\"u-1\",\"product_id\":12},{\"user_id\":\"u-1\",\"product_id\":5}]"));

        Response<List<AuthModels.WishlistRow>> getResp = apiService.getWishlists("eq.u-1").execute();
        assertTrue(getResp.isSuccessful());
        assertNotNull(getResp.body());
        assertEquals(2, getResp.body().size());
        assertEquals(12L, getResp.body().get(0).productId);

        mockWebServer.enqueue(new MockResponse().setResponseCode(201));
        Response<Void> upsertResp = apiService.upsertWishlistItems(
                java.util.Collections.singletonList(new AuthModels.WishlistRow("u-1", 99L))).execute();
        assertTrue(upsertResp.isSuccessful());

        mockWebServer.takeRequest(); // consume getWishlists
        RecordedRequest upsertReq = mockWebServer.takeRequest();
        assertEquals("/rest/v1/wishlists?on_conflict=user_id,product_id", upsertReq.getPath());
        assertEquals("resolution=ignore-duplicates,return=minimal", upsertReq.getHeader("Prefer"));
    }
}
