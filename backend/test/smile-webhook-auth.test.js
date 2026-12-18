import test from "node:test";
import assert from "node:assert/strict";
import { createHmac } from "node:crypto";
import { verifySmileWebhook } from "../src/smile-webhook-auth.js";

const partnerId = "12345";
const apiKey = "sandbox-test-key";
const timestamp = "2026-12-18T10:00:00.000Z";
const nowMs = Date.parse(timestamp);
const signature = createHmac("sha256", apiKey)
  .update(timestamp + partnerId + "sid_request", "utf8")
  .digest("base64");

test("accepts a valid Smile ID V3 signature", () => {
  assert.deepEqual(verifySmileWebhook({
    headers: { "Response-Timestamp": timestamp, "Response-Signature": signature },
    partnerId, apiKeys: [apiKey], nowMs,
  }), { ok: true });
});

test("accepts an active previous key during rotation", () => {
  assert.deepEqual(verifySmileWebhook({
    headers: { "response-timestamp": timestamp, "response-signature": signature },
    partnerId, apiKeys: ["new-key", apiKey], nowMs,
  }), { ok: true });
});

test("rejects an altered signature", () => {
  assert.equal(verifySmileWebhook({
    headers: { "response-timestamp": timestamp, "response-signature": "AAAA" },
    partnerId, apiKeys: [apiKey], nowMs,
  }).reason, "invalid_signature");
});

test("rejects missing signature headers", () => {
  assert.equal(verifySmileWebhook({
    headers: {}, partnerId, apiKeys: [apiKey], nowMs,
  }).reason, "missing_signature_headers");
});

test("rejects stale and future timestamps outside five minutes", () => {
  for (const offset of [-300001, 300001]) {
    const stale = new Date(nowMs + offset).toISOString();
    assert.equal(verifySmileWebhook({
      headers: { "response-timestamp": stale, "response-signature": signature },
      partnerId, apiKeys: [apiKey], nowMs,
    }).reason, "timestamp_out_of_window");
  }
});

test("rejects empty configuration", () => {
  assert.equal(verifySmileWebhook({
    headers: { "response-timestamp": timestamp, "response-signature": signature },
    partnerId: "", apiKeys: [], nowMs,
  }).reason, "missing_configuration");
});
