function config() {
  const baseUrl = Deno.env.get("SUPABASE_URL")?.replace(/\/$/, "");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!baseUrl || !serviceKey) throw new Error("Supabase server configuration is incomplete");
  return { baseUrl, serviceKey };
}

function headers(serviceKey, extra = {}) {
  return {
    apikey: serviceKey,
    Authorization: `Bearer ${serviceKey}`,
    "Content-Type": "application/json",
    ...extra,
  };
}

function orderUrl(filters, select) {
  const { baseUrl } = config();
  const url = new URL(`${baseUrl}/rest/v1/orders`);
  url.searchParams.set("select", select);
  for (const [key, value] of Object.entries(filters)) url.searchParams.set(key, value);
  return url;
}

async function readResponse(response) {
  const body = await response.text();
  let parsed;
  try { parsed = body ? JSON.parse(body) : null; } catch { parsed = null; }
  if (!response.ok) {
    throw new Error(parsed?.message || parsed?.hint || "Supabase request failed");
  }
  return parsed;
}

export async function getOrderForPayment(orderCode, paymentAccessToken) {
  const { serviceKey } = config();
  const url = orderUrl({
    order_code: `eq.${orderCode}`,
    payment_access_token: `eq.${paymentAccessToken}`,
  }, "order_code,payment_access_token,payment_method,payment_status,payment_review_required,status,total_amount,deposit_amount,remaining_amount,vnpay_txn_ref,vnpay_attempted_at");
  const rows = await readResponse(await fetch(url, { headers: headers(serviceKey) }));
  return Array.isArray(rows) && rows.length === 1 ? rows[0] : null;
}

export async function getOrderForVnPayTxnRef(txnRef) {
  const { baseUrl, serviceKey } = config();
  const attemptUrl = new URL(`${baseUrl}/rest/v1/vnpay_payment_attempts`);
  attemptUrl.searchParams.set("select", "order_id,amount");
  attemptUrl.searchParams.set("txn_ref", `eq.${txnRef}`);
  const attempts = await readResponse(await fetch(attemptUrl, { headers: headers(serviceKey) }));
  if (!Array.isArray(attempts) || attempts.length !== 1) return null;

  const url = orderUrl({ id: `eq.${attempts[0].order_id}` },
    "order_code,payment_access_token,payment_status,status,deposit_amount,vnpay_txn_ref");
  const rows = await readResponse(await fetch(url, { headers: headers(serviceKey) }));
  if (!Array.isArray(rows) || rows.length !== 1 || rows[0].deposit_amount !== attempts[0].amount) return null;
  return { ...rows[0], vnpay_txn_ref: txnRef };
}

export async function beginVnPayAttempt(orderCode, paymentAccessToken, currentTxnRef, nextTxnRef) {
  const { baseUrl, serviceKey } = config();
  const response = await fetch(`${baseUrl}/rest/v1/rpc/begin_vnpay_payment`, {
    method: "POST",
    headers: headers(serviceKey),
    body: JSON.stringify({
      p_order_code: orderCode,
      p_payment_access_token: paymentAccessToken,
      p_current_txn_ref: currentTxnRef,
      p_new_txn_ref: nextTxnRef,
    }),
  });
  return await readResponse(response);
}

export async function confirmVnPayPayment({ orderCode, txnRef, transactionNo, responseCode, paidAmount }) {
  const { baseUrl, serviceKey } = config();
  const response = await fetch(`${baseUrl}/rest/v1/rpc/confirm_vnpay_payment`, {
    method: "POST",
    headers: headers(serviceKey),
    body: JSON.stringify({
      p_order_code: orderCode,
      p_vnpay_txn_ref: txnRef,
      p_transaction_no: transactionNo || "",
      p_response_code: responseCode,
      p_paid_amount: paidAmount,
    }),
  });
  return await readResponse(response);
}
