import { isOptions, jsonResponse, methodNotAllowed, optionsResponse, readJsonBody } from "../_shared/http.mjs";
import { getOrderForPayment } from "../_shared/supabase-rest.mjs";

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
    return jsonResponse({
      payment_method: order.payment_method,
      order_code: order.order_code,
      payment_status: order.payment_status,
      payment_review_required: order.payment_review_required,
      status: order.status,
      total_amount: order.total_amount,
      deposit_amount: order.deposit_amount,
      remaining_amount: order.remaining_amount,
    });
  } catch (error) {
    const status = error instanceof SyntaxError ? 400 : 503;
    return jsonResponse({ error: "Không thể kiểm tra trạng thái thanh toán." }, status);
  }
});
