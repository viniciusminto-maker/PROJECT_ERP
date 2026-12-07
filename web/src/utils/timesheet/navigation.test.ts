import { test } from "node:test";
import assert from "node:assert/strict";
import { DEFAULT_ON_CALL, navigationRequest, onCallHours } from "./navigation.ts";

test("navigationRequest: formato novo e antigo", () => {
  assert.equal(navigationRequest(null), null);
  assert.deepEqual(navigationRequest({ pk: 3, start: "2026-01-01", end: "2026-01-31" }), {
    pk: 3,
    start: "2026-01-01",
    end: "2026-01-31",
  });
  assert.deepEqual(navigationRequest({ pk: 3, ini: "2026-01-02", fim: "2026-01-02" }), {
    pk: 3,
    start: "2026-01-02",
    end: "2026-01-02",
  });
  assert.deepEqual(navigationRequest({ pk: 5 }), { pk: 5, start: undefined, end: undefined });
});

test("onCallHours: lê o guardado novo, o antigo e cai no padrão", () => {
  assert.deepEqual(onCallHours(null), DEFAULT_ON_CALL);
  assert.deepEqual(onCallHours({ start: "19:00", end: "06:00" }), { start: "19:00", end: "06:00" });
  assert.deepEqual(onCallHours({ inicio: "20:00", fim: "05:00" }), {
    start: "20:00",
    end: "05:00",
  });
  assert.deepEqual(onCallHours({ start: "21:00" }), { start: "21:00", end: "07:00" });
});
