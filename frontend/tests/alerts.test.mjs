import assert from "node:assert/strict";
import test from "node:test";

import {
  MAX_ALERTS,
  parseTargetPrice,
  remainingDrop,
  sortAlerts,
  summarizeAlerts,
} from "../src/lib/alerts.ts";

function alert(productId, targetPrice, currentPrice, createdAt, reached) {
  return {
    productId,
    title: `Ürün ${productId}`,
    store: { code: "trendyol", name: "Trendyol" },
    targetPrice,
    ...(currentPrice === undefined ? {} : { currentPrice, currency: "TRY" }),
    reached: reached ?? (currentPrice !== undefined && currentPrice <= targetPrice),
    createdAt,
  };
}

const value = (input) => {
  const result = parseTargetPrice(input);
  assert.equal(result.ok, true, `${input} should parse`);
  return result.value;
};

test("reads prices written the Turkish way", () => {
  assert.equal(value("15000"), 15000);
  assert.equal(value("15.000"), 15000);
  assert.equal(value("1.250.000"), 1250000);
  assert.equal(value("15.000,50"), 15000.5);
  assert.equal(value("14999,9"), 14999.9);
  assert.equal(value(" 15 000 TL "), 15000);
  assert.equal(value("₺15.000"), 15000);
});

test("a dot that does not split groups of three is a decimal point", () => {
  assert.equal(value("15000.50"), 15000.5);
  assert.equal(value("99.9"), 99.9);
  assert.equal(value("0.5"), 0.5);
});

test("rejects empty, non-numeric, non-positive and too precise input", () => {
  for (const input of [
    "",
    "   ",
    "abc",
    "15,000,00",
    "1.5.0",
    "-100",
    "0",
    "0,00",
    "10,999",
    "10.999,5,1",
  ]) {
    const result = parseTargetPrice(input);
    assert.equal(result.ok, false, `${JSON.stringify(input)} should be rejected`);
    assert.equal(typeof result.message, "string");
  }
});

test("rejects targets the database column cannot hold", () => {
  assert.equal(parseTargetPrice("100000000000000").ok, false);
  assert.equal(value("99999999999999"), 99999999999999);
});

test("remaining drop is the gap to the target while it is not reached", () => {
  assert.equal(remainingDrop(alert(1, 100.1, 100.3, "2026-12-01T10:00:00Z")), 0.2);
  assert.equal(remainingDrop(alert(1, 100, 90, "2026-12-01T10:00:00Z")), undefined);
  assert.equal(remainingDrop(alert(1, 100, undefined, "2026-12-01T10:00:00Z")), undefined);
});

test("reached alerts come first, newest first within each group", () => {
  const waitingOld = alert(1, 100, 150, "2026-12-01T10:00:00Z");
  const reachedOld = alert(2, 100, 90, "2026-12-02T10:00:00Z");
  const waitingNew = alert(3, 100, undefined, "2026-12-03T10:00:00Z");
  const reachedNew = alert(4, 100, 100, "2026-12-04T10:00:00Z");
  const input = [waitingOld, reachedOld, waitingNew, reachedNew];

  assert.deepEqual(
    sortAlerts(input).map((item) => item.productId),
    [4, 2, 3, 1],
  );
  assert.deepEqual(
    input.map((item) => item.productId),
    [1, 2, 3, 4],
  );
});

test("summarizes counts and the backend limit", () => {
  const alerts = [
    alert(1, 100, 90, "2026-12-01T10:00:00Z"),
    alert(2, 100, 110, "2026-12-01T10:00:00Z"),
  ];
  assert.deepEqual(summarizeAlerts(alerts), { count: 2, reachedCount: 1, full: false });
  assert.deepEqual(summarizeAlerts([]), { count: 0, reachedCount: 0, full: false });

  const many = Array.from({ length: MAX_ALERTS }, (_, index) =>
    alert(index + 1, 100, 110, "2026-12-01T10:00:00Z"),
  );
  assert.equal(summarizeAlerts(many).full, true);
  assert.equal(summarizeAlerts(many.slice(1)).full, false);
});
