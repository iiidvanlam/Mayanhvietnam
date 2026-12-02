const VN_TIME_ZONE = "Asia/Ho_Chi_Minh";

function encodeVnPay(value) {
  return encodeURIComponent(String(value))
    .replace(/%20/g, "+")
    .replace(/[!'()~]/g, (character) => `%${character.charCodeAt(0).toString(16).toUpperCase()}`);
}

function formatVnPayDate(timestamp) {
  const parts = new Intl.DateTimeFormat("en-GB", {
    timeZone: VN_TIME_ZONE,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
    hourCycle: "h23",
  }).formatToParts(new Date(timestamp));
  const values = Object.fromEntries(parts.map(({ type, value }) => [type, value]));
  return `${values.year}${values.month}${values.day}${values.hour}${values.minute}${values.second}`;
}

function sanitizeOrderInfo(value) {
  return String(value ?? "")
    .replace(/[đĐ]/g, (character) => character === "đ" ? "d" : "D")
    .normalize("NFKD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/[^A-Za-z0-9 .,#:_/-]/g, " ")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, 255);
}

async function hmacSha512(secret, value) {
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-512" },
    false,
    ["sign"],
  );
  const digest = new Uint8Array(await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(value)));
  return Array.from(digest, (byte) => byte.toString(16).padStart(2, "0")).join("");
}

function entriesFrom(params) {
  if (params instanceof URLSearchParams) return [...params.entries()];
  if (params instanceof Map) return [...params.entries()];
  if (params && typeof params === "object") return Object.entries(params);
  return [];
}

function compareKeys([left], [right]) {
  return left < right ? -1 : left > right ? 1 : 0;
}

function canonicalVnPayData(params) {
  const seen = new Set();
  const fields = [];
  for (const [key, value] of entriesFrom(params)) {
    if (!key.startsWith("vnp_") || key === "vnp_SecureHash" || key === "vnp_SecureHashType") continue;
    if (seen.has(key)) return null;
    seen.add(key);
    if (value !== "") fields.push([key, String(value)]);
  }
  fields.sort(compareKeys);
  return fields.map(([key, value]) => `${key}=${encodeVnPay(value)}`).join("&");
}

function safeHashEquals(left, right) {
  if (typeof left !== "string" || typeof right !== "string" || left.length !== right.length) return false;
  let difference = 0;
  for (let index = 0; index < left.length; index++) {
    difference |= left.charCodeAt(index) ^ right.charCodeAt(index);
  }
  return difference === 0;
}

export async function buildVnPayPaymentUrl({
  config,
  txnRef,
  amountVnd,
  orderInfo,
  clientIp,
  now = Date.now(),
  expireMinutes = 15,
}) {
  if (!config?.tmnCode || !config?.hashSecret || !config?.payUrl || !config?.returnUrl) {
    throw new Error("VNPAY server configuration is incomplete");
  }
  if (!/^[A-Za-z0-9_-]{1,100}$/.test(String(txnRef ?? ""))) {
    throw new Error("VNPay transaction reference is invalid");
  }
  if (!Number.isSafeInteger(amountVnd) || amountVnd <= 0 || amountVnd > Number.MAX_SAFE_INTEGER / 100) {
    throw new Error("VNPay amount is invalid");
  }
  if (!Number.isInteger(expireMinutes) || expireMinutes <= 0 || expireMinutes > 60) {
    throw new Error("VNPay expiry is invalid");
  }

  const payUrl = new URL(config.payUrl);
  const returnUrl = new URL(config.returnUrl);
  const paymentHost = payUrl.hostname.toLowerCase();
  const trustedPaymentHost = paymentHost === "vnpayment.vn"
    || paymentHost.endsWith(".vnpayment.vn")
    || paymentHost === "vnpay.vn"
    || paymentHost.endsWith(".vnpay.vn");
  if (payUrl.protocol !== "https:" || !trustedPaymentHost || returnUrl.protocol !== "https:") {
    throw new Error("VNPay URLs must use trusted HTTPS endpoints");
  }

  const requestedIp = String(clientIp || "").trim();
  const safeClientIp = requestedIp.length <= 45 && /^[0-9a-f:.]+$/i.test(requestedIp)
    ? requestedIp
    : "127.0.0.1";

  const params = new Map([
    ["vnp_Version", "2.1.0"],
    ["vnp_Command", "pay"],
    ["vnp_TmnCode", config.tmnCode.trim()],
    ["vnp_Amount", String(amountVnd * 100)],
    ["vnp_CurrCode", "VND"],
    ["vnp_TxnRef", String(txnRef)],
    ["vnp_OrderInfo", sanitizeOrderInfo(orderInfo)],
    ["vnp_OrderType", "other"],
    ["vnp_Locale", "vn"],
    ["vnp_ReturnUrl", returnUrl.toString()],
    ["vnp_IpAddr", safeClientIp],
    ["vnp_CreateDate", formatVnPayDate(now)],
    ["vnp_ExpireDate", formatVnPayDate(now + expireMinutes * 60_000)],
  ]);
  const hashData = [...params.entries()]
    .sort(compareKeys)
    .map(([key, value]) => `${key}=${encodeVnPay(value)}`)
    .join("&");
  const signature = await hmacSha512(config.hashSecret.trim(), hashData);

  for (const [key, value] of [...params.entries()].sort(compareKeys)) payUrl.searchParams.set(key, value);
  payUrl.searchParams.set("vnp_SecureHash", signature);
  return payUrl.toString();
}

export async function verifyVnPayReturn(params, secret) {
  if (typeof secret !== "string" || !secret.trim()) return false;
  const entries = entriesFrom(params);
  const suppliedHash = entries.find(([key]) => key === "vnp_SecureHash")?.[1];
  const canonicalData = canonicalVnPayData(params);
  if (typeof suppliedHash !== "string" || !canonicalData) return false;
  const expectedHash = await hmacSha512(secret.trim(), canonicalData);
  return safeHashEquals(suppliedHash.toLowerCase(), expectedHash);
}

export function parseVnPayAmount(rawAmount) {
  if (typeof rawAmount !== "string" || !/^\d+$/.test(rawAmount)) return null;
  const amount = Number(rawAmount);
  if (!Number.isSafeInteger(amount) || amount <= 0 || amount % 100 !== 0) return null;
  const amountVnd = amount / 100;
  return Number.isSafeInteger(amountVnd) ? amountVnd : null;
}

export function createVnPayTxnRef() {
  return `MAVN${crypto.randomUUID().replaceAll("-", "")}`;
}

export function buildVnPayAppReturnUrl(orderCode) {
  const url = new URL("mayanhvietnam://payment/vnpay");
  url.searchParams.set("order_code", String(orderCode));
  return url.toString();
}

function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll("\"", "&quot;")
    .replaceAll("'", "&#39;");
}

export function buildVnPayReturnHtml({
  orderCode,
  paymentStatus = "",
  paymentReviewRequired = false,
  appReturnUrl = "",
}) {
  const safeOrderCode = escapeHtml(orderCode || "MAVN");
  const targetUrl = appReturnUrl || buildVnPayAppReturnUrl(orderCode || "");
  const safeHref = escapeHtml(targetUrl);
  const status = String(paymentStatus || "").toLowerCase();
  const isReview = Boolean(paymentReviewRequired) || status === "review_required";
  const isPaid = !isReview && (status === "deposit_paid" || status === "paid");

  const title = isPaid
    ? "Đã xác nhận tiền cọc VNPay"
    : isReview
      ? "Giao dịch cần cửa hàng đối soát"
      : "Giao dịch VNPay chưa hoàn tất";
  const subtitle = isPaid
    ? "Tiền cọc cho đơn hàng đã được ghi nhận. Đang chuyển về ứng dụng Máy Ảnh Việt Nam…"
    : isReview
      ? "Hệ thống đã ghi nhận giao dịch để cửa hàng kiểm tra đối soát. Vui lòng quay lại ứng dụng để xem chi tiết."
      : "Thanh toán chưa hoàn tất hoặc đã bị hủy. Bạn có thể quay lại ứng dụng để thử thanh toán lại tiền cọc.";
  const accentColor = isPaid ? "#198754" : isReview ? "#B45309" : "#FF6A00";

  return `<!doctype html>
<html lang="vi">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta http-equiv="refresh" content="0;url=${safeHref}">
  <title>${escapeHtml(title)} — Máy Ảnh Việt Nam</title>
  <style>
    body{margin:0;padding:24px;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background:#F5F6F8;color:#151414;display:flex;align-items:center;justify-content:center;min-height:100vh;box-sizing:border-box}
    .card{width:100%;max-width:420px;background:#fff;border-radius:16px;padding:28px 24px;box-shadow:0 8px 24px rgba(0,0,0,.08);text-align:center}
    .brand{color:#FF6A00;font-weight:800;font-size:15px;letter-spacing:.6px;margin-bottom:14px}
    .badge{display:inline-block;padding:6px 14px;border-radius:999px;background:${accentColor};color:#fff;font-size:12px;font-weight:700;margin-bottom:12px}
    h1{font-size:20px;margin:0 0 8px;line-height:1.3}
    p{font-size:14px;color:#555;line-height:1.5;margin:0 0 20px}
    .code{background:#FFF3EB;color:#E65F00;font-weight:700;padding:10px 14px;border-radius:10px;margin-bottom:20px;font-size:15px}
    .btn{display:block;width:100%;box-sizing:border-box;background:#FF6A00;color:#fff;text-decoration:none;font-weight:700;padding:14px 16px;border-radius:10px;font-size:15px}
  </style>
</head>
<body>
  <div class="card">
    <div class="brand">MÁY ẢNH VIỆT NAM</div>
    <div class="badge">${isPaid ? "THÀNH CÔNG" : isReview ? "CẦN ĐỐI SOÁT" : "CHỜ THANH TOÁN"}</div>
    <h1>${escapeHtml(title)}</h1>
    <p>${escapeHtml(subtitle)}</p>
    <div class="code">Mã đơn: ${safeOrderCode}</div>
    <a class="btn" href="${safeHref}">Mở lại ứng dụng Máy Ảnh Việt Nam</a>
  </div>
  <script>
    try { window.location.replace(${JSON.stringify(targetUrl)}); } catch (_) {}
  </script>
</body>
</html>`;
}
