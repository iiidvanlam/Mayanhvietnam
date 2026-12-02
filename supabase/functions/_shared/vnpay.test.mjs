import assert from "node:assert/strict";
import test from "node:test";
import {
  buildVnPayPaymentUrl,
  buildVnPayAppReturnUrl,
  buildVnPayReturnHtml,
  parseVnPayAmount,
  verifyVnPayReturn,
} from "./vnpay.mjs";

const config = {
  tmnCode: "MAVNTEST",
  hashSecret: "server-only-test-secret",
  payUrl: "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html",
  returnUrl: "https://project.supabase.co/functions/v1/vnpay-return",
};

test("payment URL signs a VND deposit and includes a Vietnam expiry window", async () => {
  const url = new URL(await buildVnPayPaymentUrl({
    config,
    txnRef: "MAVN-TXN-001",
    amountVnd: 1_250_000,
    orderInfo: "Đặt cọc đơn hàng MAVN-001",
    clientIp: "203.0.113.5",
    now: Date.UTC(2026, 10, 26, 10, 0, 0),
    expireMinutes: 15,
  }));

  assert.equal(url.searchParams.get("vnp_Amount"), "125000000");
  assert.equal(url.searchParams.get("vnp_TxnRef"), "MAVN-TXN-001");
  assert.equal(url.searchParams.get("vnp_OrderInfo"), "Dat coc don hang MAVN-001");
  assert.equal(url.searchParams.get("vnp_CreateDate"), "20261126170000");
  assert.equal(url.searchParams.get("vnp_ExpireDate"), "20261126171500");
  assert.equal(url.searchParams.get("vnp_SecureHash").length, 128);
  assert.equal(url.href.includes(config.hashSecret), false);
  assert.equal(await verifyVnPayReturn(url.searchParams, config.hashSecret), true);
});

test("return signature rejects a changed amount and an invalid hash", async () => {
  const url = new URL(await buildVnPayPaymentUrl({
    config,
    txnRef: "MAVN-TXN-002",
    amountVnd: 500_000,
    orderInfo: "Dat coc don hang MAVN-002",
    clientIp: "203.0.113.5",
    now: Date.UTC(2026, 10, 26, 10, 0, 0),
  }));

  const tampered = new URLSearchParams(url.searchParams);
  tampered.set("vnp_Amount", "1");
  assert.equal(await verifyVnPayReturn(tampered, config.hashSecret), false);

  const invalidHash = new URLSearchParams(url.searchParams);
  invalidHash.set("vnp_SecureHash", "0".repeat(128));
  assert.equal(await verifyVnPayReturn(invalidHash, config.hashSecret), false);
});

test("amount parsing accepts only exact whole VND values", () => {
  assert.equal(parseVnPayAmount("125000000"), 1_250_000);
  assert.equal(parseVnPayAmount("125000001"), null);
  assert.equal(parseVnPayAmount("0"), null);
  assert.equal(parseVnPayAmount("12x000000"), null);
  assert.equal(parseVnPayAmount(""), null);
});

test("app return link contains no payment bearer token", () => {
  const url = new URL(buildVnPayAppReturnUrl("MAVN-20261127-ABCDE"));
  assert.equal(url.protocol, "mayanhvietnam:");
  assert.equal(url.searchParams.get("order_code"), "MAVN-20261127-ABCDE");
  assert.equal(url.searchParams.has("payment_access_token"), false);
});

test("payment URL rejects untrusted endpoints and normalizes malformed client IP", async () => {
  await assert.rejects(() => buildVnPayPaymentUrl({
    config: { ...config, payUrl: "http://sandbox.vnpayment.vn/payment" },
    txnRef: "MAVN-TXN-003",
    amountVnd: 100_000,
    orderInfo: "Dat coc",
    clientIp: "127.0.0.1",
  }), /trusted HTTPS/);

  await assert.rejects(() => buildVnPayPaymentUrl({
    config: { ...config, payUrl: "https://attacker.example/payment" },
    txnRef: "MAVN-TXN-004",
    amountVnd: 100_000,
    orderInfo: "Dat coc",
    clientIp: "127.0.0.1",
  }), /trusted HTTPS/);

  const url = new URL(await buildVnPayPaymentUrl({
    config,
    txnRef: "MAVN-TXN-005",
    amountVnd: 100_000,
    orderInfo: "Dat coc",
    clientIp: "not-an-ip",
  }));
  assert.equal(url.searchParams.get("vnp_IpAddr"), "127.0.0.1");
});

test("return HTML includes deep-link fallback, status copy, and escapes untrusted input", () => {
  const paidHtml = buildVnPayReturnHtml({
    orderCode: "MAVN-20261128-ABCDE",
    paymentStatus: "deposit_paid",
    paymentReviewRequired: false,
    appReturnUrl: buildVnPayAppReturnUrl("MAVN-20261128-ABCDE"),
  });
  assert.equal(paidHtml.includes("Đã xác nhận tiền cọc VNPay"), true);
  assert.equal(paidHtml.includes("mayanhvietnam://payment/vnpay?order_code=MAVN-20261128-ABCDE"), true);
  assert.equal(paidHtml.includes("Mở lại ứng dụng Máy Ảnh Việt Nam"), true);

  const reviewHtml = buildVnPayReturnHtml({
    orderCode: "<script>alert(1)</script>",
    paymentStatus: "deposit_paid",
    paymentReviewRequired: true,
    appReturnUrl: "mayanhvietnam://payment/vnpay?order_code=SAFE",
  });
  assert.equal(reviewHtml.includes("Giao dịch cần cửa hàng đối soát"), true);
  assert.equal(reviewHtml.includes("<script>alert(1)</script>"), false);
  assert.equal(reviewHtml.includes("&lt;script&gt;alert(1)&lt;/script&gt;"), true);
});
