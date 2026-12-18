const { test } = require("node:test");
const assert = require("node:assert/strict");
const { __test } = require("./index.js");

const {
  validateChatPayload,
  isBloodCompatible,
  normalizeBloodGroup,
  calculateDistanceKm,
} = __test;

test("validateChatPayload rejects empty, oversized and malformed input", () => {
  assert.ok(validateChatPayload(null).error);
  assert.ok(validateChatPayload({ message: "" }).error);
  assert.ok(validateChatPayload({ message: "x".repeat(1001) }).error);
  assert.ok(validateChatPayload({ message: 42 }).error);
});

test("validateChatPayload trims history, caps sizes and normalizes roles", () => {
  const history = Array.from({ length: 20 }, (_, i) => ({
    role: i % 2 === 0 ? "user" : "ai",
    text: "t".repeat(5000),
  }));
  const parsed = validateChatPayload({ message: "  রক্তদানের পর কী খাব?  ", history });
  assert.equal(parsed.error, undefined);
  assert.equal(parsed.message, "রক্তদানের পর কী খাব?");
  assert.equal(parsed.history.length, 8);
  assert.equal(parsed.history[0].role, "user");
  assert.equal(parsed.history[1].role, "model");
  for (const h of parsed.history) assert.ok(h.text.length <= 2000);
});

test("blood group normalization and compatibility stay correct", () => {
  assert.equal(normalizeBloodGroup(" ab+ "), "AB+");
  assert.equal(normalizeBloodGroup("Z+"), null);
  assert.equal(isBloodCompatible("O-", "AB+"), true);
  assert.equal(isBloodCompatible("A+", "O+"), false);
  assert.equal(isBloodCompatible("B+", "B+"), true);
  assert.equal(isBloodCompatible(null, "A+"), false);
});

test("haversine distance is stable for identical and far apart points", () => {
  assert.equal(calculateDistanceKm(23.8, 90.4, 23.8, 90.4), 0);
  const dhakaToChittagong = calculateDistanceKm(23.8103, 90.4125, 22.3569, 91.7832);
  assert.ok(dhakaToChittagong > 200 && dhakaToChittagong < 270, String(dhakaToChittagong));
});
