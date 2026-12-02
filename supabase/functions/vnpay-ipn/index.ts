import { parseVnPayAmount, verifyVnPayReturn } from "../_shared/vnpay.mjs";
import { confirmVnPayPayment, getOrderForVnPayTxnRef } from "../_shared/supabase-rest.mjs";
import { corsHeaders, jsonResponse } from "../_shared/http.mjs";

function ipnReply(code: string, message: string, status = 200) {
  return jsonResponse({ RspCode: code, Message: message }, status);
}

async function readParams(request: Request) {
  if (request.method === "GET") return new URL(request.url).searchParams;
  const contentType = request.headers.get("content-type") || "";
  if (contentType.includes("application/x-www-form-urlencoded")) {
    const raw = await request.text();
    if (raw.length > 8192) throw new Error("Request too large");
    return new URLSearchParams(raw);
  }
  return new URLSearchParams();
}

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "GET" && request.method !== "POST") return ipnReply("99", "Method not allowed", 405);

  try {
    const params = await readParams(request);
    if (!(await verifyVnPayReturn(params, Deno.env.get("VNPAY_HASH_SECRET") || ""))) {
      return ipnReply("97", "Invalid signature");
    }
    if (params.get("vnp_TmnCode") !== (Deno.env.get("VNPAY_TMN_CODE") || "")) {
      return ipnReply("97", "Invalid merchant");
    }

    const txnRef = params.get("vnp_TxnRef") || "";
    const order = await getOrderForVnPayTxnRef(txnRef);
    if (!order) return ipnReply("01", "Order not found");

    const amountVnd = parseVnPayAmount(params.get("vnp_Amount") || "");
    if (amountVnd === null || amountVnd !== order.deposit_amount) return ipnReply("04", "Invalid amount");

    const responseCode = params.get("vnp_ResponseCode") || "";
    const transactionStatus = params.get("vnp_TransactionStatus") || "";
    const confirmedCode = responseCode === "00" && transactionStatus === "00" ? "00" : responseCode === "00" ? "99" : responseCode;
    const result = await confirmVnPayPayment({
      orderCode: order.order_code,
      txnRef,
      transactionNo: params.get("vnp_TransactionNo") || "",
      responseCode: confirmedCode,
      paidAmount: amountVnd,
    });
    if (result?.duplicate_payment || result?.manual_review) {
      return ipnReply("00", "Payment recorded for manual reconciliation");
    }
    return result?.already_processed
      ? ipnReply("02", "Transaction already processed")
      : ipnReply("00", "Confirm Success");
  } catch {
    return ipnReply("99", "Unknown error", 500);
  }
});
