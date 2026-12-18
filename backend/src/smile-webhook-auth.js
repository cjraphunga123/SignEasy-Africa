import { createHmac, timingSafeEqual } from "node:crypto";

/**
 * Verify Smile ID V3 webhook authentication headers.
 * Per Smile ID's published procedure:
 * HMAC-SHA256(API_KEY, Response-Timestamp + Partner_ID + "sid_request"),
 * Base64 encoded. Reject timestamps older/newer than the allowed window.
 *
 * Do not log headers, keys, raw webhook payloads or identity data.
 */
export function verifySmileWebhook({
  headers,
  partnerId,
  apiKeys,
  nowMs = Date.now(),
  toleranceMs = 5 * 60 * 1000,
}) {
  const normalized = Object.fromEntries(
    Object.entries(headers ?? {}).map(([key, value]) => [key.toLowerCase(), value]),
  );
  const timestamp = normalized["response-timestamp"];
  const supplied = normalized["response-signature"];

  if (typeof partnerId !== "string" || !partnerId.trim()) {
    return { ok: false, reason: "missing_configuration" };
  }
  if (typeof timestamp !== "string" || typeof supplied !== "string") {
    return { ok: false, reason: "missing_signature_headers" };
  }
  const timestampMs = Date.parse(timestamp);
  if (!Number.isFinite(timestampMs) || Math.abs(nowMs - timestampMs) > toleranceMs) {
    return { ok: false, reason: "timestamp_out_of_window" };
  }

  const keys = (Array.isArray(apiKeys) ? apiKeys : [apiKeys])
    .filter((key) => typeof key === "string" && key.length > 0);
  if (keys.length === 0) return { ok: false, reason: "missing_configuration" };

  const valid = keys.some((apiKey) => {
    const expected = createHmac("sha256", apiKey)
      .update(timestamp + partnerId + "sid_request", "utf8")
      .digest();
    let received;
    try {
      received = Buffer.from(supplied, "base64");
    } catch {
      return false;
    }
    return received.length === expected.length && timingSafeEqual(received, expected);
  });

  return valid ? { ok: true } : { ok: false, reason: "invalid_signature" };
}
