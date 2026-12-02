import assert from "node:assert/strict";
import test from "node:test";
import { getOrderForVnPayTxnRef } from "./supabase-rest.mjs";

async function withMockedSupabaseRest(responses, run) {
  const previousDeno = globalThis.Deno;
  const previousFetch = globalThis.fetch;
  const requests = [];
  globalThis.Deno = {
    env: {
      get: (key) => ({
        SUPABASE_URL: "https://project.example",
        SUPABASE_SERVICE_ROLE_KEY: "server-only-test-key",
      })[key],
    },
  };
  globalThis.fetch = async (request) => {
    requests.push(new URL(request));
    const responseBody = responses.shift();
    return new Response(JSON.stringify(responseBody), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  };

  try {
    await run(requests);
  } finally {
    globalThis.fetch = previousFetch;
    if (previousDeno === undefined) delete globalThis.Deno;
    else globalThis.Deno = previousDeno;
  }
}

test("late VNPay callback resolves an old transaction reference through its attempt record", async () => {
  await withMockedSupabaseRest([
    [{ order_id: 42, amount: 250_000 }],
    [{
      order_code: "MAVN-20261127-ABCDE",
      payment_access_token: "a".repeat(32),
      payment_status: "pending_vnpay",
      status: "pending",
      deposit_amount: 250_000,
      vnpay_txn_ref: "newer-attempt",
    }],
  ], async (requests) => {
    const order = await getOrderForVnPayTxnRef("older-attempt");

    assert.equal(order.order_code, "MAVN-20261127-ABCDE");
    assert.equal(order.vnpay_txn_ref, "older-attempt");
    assert.equal(requests.length, 2);
    assert.equal(requests[0].pathname, "/rest/v1/vnpay_payment_attempts");
    assert.equal(requests[0].searchParams.get("txn_ref"), "eq.older-attempt");
    assert.equal(requests[1].searchParams.get("id"), "eq.42");
  });
});

test("attempt lookup rejects a recorded amount that no longer matches the order", async () => {
  await withMockedSupabaseRest([
    [{ order_id: 42, amount: 1 }],
    [{ order_code: "MAVN-20261127-ABCDE", deposit_amount: 250_000 }],
  ], async () => {
    assert.equal(await getOrderForVnPayTxnRef("older-attempt"), null);
  });
});
