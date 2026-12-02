import {
  buildVnPayAppReturnUrl,
  parseVnPayAmount,
  verifyVnPayReturn,
} from "../_shared/vnpay.mjs";
import { getOrderForVnPayTxnRef, confirmVnPayPayment } from "../_shared/supabase-rest.mjs";
import { isOptions, optionsResponse, textResponse } from "../_shared/http.mjs";

async function handleReturn(request: Request) {
  const params = new URL(request.url).searchParams;
  const secret = Deno.env.get("VNPAY_HASH_SECRET") || "";
  const tmnCode = Deno.env.get("VNPAY_TMN_CODE") || "";
  if (!(await verifyVnPayReturn(params, secret))) return textResponse("Không xác thực được kết quả từ VNPay.", 400);
  if (params.get("vnp_TmnCode") !== tmnCode) return textResponse("Mã merchant VNPay không khớp.", 400);

  const txnRef = params.get("vnp_TxnRef") || "";
  const order = await getOrderForVnPayTxnRef(txnRef);
  if (!order) return textResponse("Không tìm thấy giao dịch đặt cọc.", 404);

  const amountVnd = parseVnPayAmount(params.get("vnp_Amount") || "");
  if (amountVnd === null || amountVnd !== order.deposit_amount) {
    return textResponse("Số tiền VNPay không khớp với tiền cọc của đơn hàng.", 400);
  }
  const responseCode = params.get("vnp_ResponseCode") || "";
  const transactionStatus = params.get("vnp_TransactionStatus") || "";
  const confirmedCode = responseCode === "00" && transactionStatus === "00" ? "00" : responseCode === "00" ? "99" : responseCode;
  const confirmation = await confirmVnPayPayment({
    orderCode: order.order_code,
    txnRef,
    transactionNo: params.get("vnp_TransactionNo") || "",
    responseCode: confirmedCode,
    paidAmount: amountVnd,
  });

  const appReturnUrl = buildVnPayAppReturnUrl(order.order_code);
  const status = String(confirmation?.payment_status || order.payment_status || "").toLowerCase();
  const isReview = Boolean(
    confirmation?.manual_review
    || confirmation?.duplicate_payment
    || confirmation?.payment_review_required
    || status === "review_required",
  );
  const isPaid = !isReview && (status === "deposit_paid" || status === "paid");
  const fallbackMessage = isPaid
    ? `Đã xác nhận tiền cọc VNPay cho đơn ${order.order_code}. Vui lòng quay lại ứng dụng Máy Ảnh Việt Nam.`
    : isReview
      ? `Giao dịch đơn ${order.order_code} đang chờ cửa hàng đối soát. Vui lòng quay lại ứng dụng Máy Ảnh Việt Nam.`
      : `Giao dịch VNPay cho đơn ${order.order_code} chưa hoàn tất. Vui lòng quay lại ứng dụng Máy Ảnh Việt Nam.`;

  return new Response(fallbackMessage, {
    status: 302,
    headers: {
      Location: appReturnUrl,
      "Content-Type": "text/plain; charset=utf-8",
      "Cache-Control": "no-store",
    },
  });
}

Deno.serve(async (request) => {
  if (isOptions(request)) return optionsResponse();
  if (request.method !== "GET") return textResponse("Method not allowed", 405);
  try {
    return await handleReturn(request);
  } catch {
    return textResponse("Chưa thể xác nhận giao dịch. Vui lòng mở lại ứng dụng để kiểm tra trạng thái đơn.", 502);
  }
});
