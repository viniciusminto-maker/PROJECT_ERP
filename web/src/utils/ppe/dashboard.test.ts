import { test } from "node:test";
import assert from "node:assert/strict";
import { daysAgoIso, upcomingSwaps, ifTrue, movementReportParams } from "./dashboard.ts";

test("daysAgoIso", () => {
  assert.equal(daysAgoIso(0), new Date().toISOString().slice(0, 10));
  assert.equal(daysAgoIso(1), new Date(Date.now() - 864e5).toISOString().slice(0, 10));
});

test("upcomingSwaps filtra até o limite e ordena", () => {
  const p = [
    { n: "a", nextReplacement: "2026-12-10" },
    { n: "b", nextReplacement: null },
    { n: "c", nextReplacement: "2026-11-01" },
    { n: "d", nextReplacement: "2026-11-20" },
  ];
  assert.deepEqual(
    upcomingSwaps(p, "2026-11-30").map((x) => x.n),
    ["c", "d"],
  );
});

test("ifTrue", () => {
  assert.equal(ifTrue(0, "laranja"), "");
  assert.equal(ifTrue(2, "laranja"), "laranja");
});

test("movementReportParams: o tipo vai como movementType", () => {
  assert.deepEqual(
    movementReportParams({
      q: "ana",
      from: "2026-11-01",
      to: "2026-11-30",
      type: "DELIVERY",
      status: "PENDING",
    }),
    { q: "ana", from: "2026-11-01", to: "2026-11-30", movementType: "DELIVERY", status: "PENDING" },
  );
});

test("trocas no ano 29405 não contam como vencidas e a data aparece inteira", async () => {
  const { formatDateBr, isoDateKey } = await import("../format.ts");
  assert.equal(formatDateBr("+29405-11-11"), "11/11/29405");
  assert.equal(formatDateBr("2026-10-28"), "28/10/2026");
  assert.ok(isoDateKey("+29405-11-11") > isoDateKey("2026-11-23"));
  assert.deepEqual(
    upcomingSwaps(
      [{ nextReplacement: "+29405-11-11" }, { nextReplacement: "2026-11-20" }],
      "2026-11-30",
    ),
    [{ nextReplacement: "2026-11-20" }],
  );
});
