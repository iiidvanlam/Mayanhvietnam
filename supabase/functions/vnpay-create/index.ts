import { createVnPayTxnRef, buildVnPayPaymentUrl } from "../_shared/vnpay.mjs";
import { isOptions, jsonResponse, methodNotAllowed, optionsResponse, readJsonBody } from "../_shared/http.mjs";
import { beginVnPayAttempt, getOrderForPayment } from "../_shared/supabase-rest.mjs";

Deno.serve(async (request) => {
  if (isOptions(request)) return optionsResponse();
  if (request.method !== "POST") return methodNotAllowed();

  try {
    const body = await readJsonBody(request);
    const orderCode = typeof body?.order_code === "string" ? body.order_code.trim() : "";
    const accessToken = typeof body?.payment_access_token === "string" ? body.payment_access_token.trim() : "";
    if (!/^[A-Za-z0-9_-]{1,64}$/.test(orderCode) || !/^[a-f0-9]{32}$/i.test(accessToken)) {
      return jsonResponse({ error: "Mã đơn hàng hoặc mã thanh toán không hợp lệ." }, 400);
    }

    const order = await getOrderForPayment(orderCode, accessToken);
    if (!order) return jsonResponse({ error: "Không tìm thấy đơn hàng." }, 404);
    if (order.payment_method !== "BANK_TRANSFER") {
      return jsonResponse({ error: "Chỉ phương thức chuyển khoản mới sử dụng VNPay." }, 409);
    }
    if (order.status === "cancelled") return jsonResponse({ error: "Đơn hàng đã bị hủy." }, 409);
    if (order.payment_review_required || order.payment_status === "review_required") {
      return jsonResponse({ error: "Đơn hàng đang cần cửa hàng đối soát giao dịch." }, 409);
    }
    if (order.payment_status === "refunded") {
      return jsonResponse({ error: "Đơn hàng đã được hoàn tiền." }, 409);
    }
    if (["deposit_paid", "paid"].includes(order.payment_status)) {
      return jsonResponse({ error: "Đơn hàng đã thanh toán tiền cọc." }, 409);
    }
    if (!Number.isSafeInteger(order.deposit_amount) || order.deposit_amount <= 0) {
      return jsonResponse({ error: "Đơn hàng không có khoản đặt cọc hợp lệ." }, 409);
    }

    const config = {
      tmnCode: Deno.env.get("VNPAY_TMN_CODE") || "",
      hashSecret: Deno.env.get("VNPAY_HASH_SECRET") || "",
      payUrl: Deno.env.get("VNPAY_PAY_URL") || "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html",
      returnUrl: `${Deno.env.get("SUPABASE_URL")?.replace(/\/$/, "")}/functions/v1/vnpay-return`,
    };
    if (!config.tmnCode.trim() || !config.hashSecret.trim()) {
      return jsonResponse({
        error: "Cổng VNPay chưa được cấu hình VNPAY_TMN_CODE / VNPAY_HASH_SECRET trên Supabase Edge Functions Secrets.",
      }, 503);
    }

    const nextTxnRef = createVnPayTxnRef();
    const paymentUrl = await buildVnPayPaymentUrl({
      config,
      txnRef: nextTxnRef,
      amountVnd: order.deposit_amount,
      orderInfo: `Dat coc don hang ${order.order_code}`,
      clientIp: request.headers.get("cf-connecting-ip") || "127.0.0.1",
    });

    await beginVnPayAttempt(order.order_code, accessToken, order.vnpay_txn_ref || "", nextTxnRef);
    return jsonResponse({ payment_url: paymentUrl, vnpay_txn_ref: nextTxnRef });
  } catch (error) {
    const message = error instanceof Error ? error.message : "Không thể tạo liên kết VNPay.";
    const isConflict = message.includes("đang có")
      || message.includes("hết hạn")
      || message.includes("active, expired, or already confirmed");
    const isBadRequest = error instanceof SyntaxError || message.includes("Request is too large");
    const status = isConflict ? 409 : isBadRequest ? 400 : 500;
    const publicMessage = isConflict
      ? "Giao dịch cọc đang được xử lý hoặc vừa được tạo. Vui lòng kiểm tra trạng thái đơn hoặc đợi vài giây rồi thử lại."
      : isBadRequest
        ? "Dữ liệu yêu cầu không hợp lệ."
        : "Chưa thể tạo liên kết thanh toán lúc này. Vui lòng thử lại sau.";
    return jsonResponse({ error: publicMessage }, status);
  }
});
