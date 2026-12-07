import { test } from "node:test";
import assert from "node:assert/strict";
import { periodHint, dayDiff, settleMode, progress, skipDetails } from "./rules.ts";

const br = (d: string) => d.split("-").reverse().join("/");

test("difDias", () => {
  assert.equal(dayDiff("2026-11-01", "2026-11-30"), 29);
  assert.equal(dayDiff("2026-10-26", "2026-11-02"), 7); // atravessa o fim do horário de verão sem errar
});

test("dicaPeriodo avisa pulo, refazer e erro", () => {
  assert.equal(periodHint("2026-11-01", "", "2026-11-30", br), null);
  assert.equal(periodHint("2026-11-01", "2026-11-30", "2026-11-01", br)?.type, "error");
  const p = periodHint("2026-11-01", "2026-11-05", "2026-11-30", br);
  assert.equal(p?.type, "skip");
  assert.match(p?.text ?? "", /Pula 4 dia/);
  assert.equal(periodHint("2026-11-01", "2026-10-25", "2026-11-30", br)?.type, "redo");
  assert.match(periodHint("2026-11-01", "2026-11-01", "2026-11-30", br)?.text ?? "", /30 dia/);
});

test("modoQuitar e progresso", () => {
  assert.equal(settleMode(true, true), "both");
  assert.equal(settleMode(false, true), "negative");
  assert.equal(settleMode(false, false), null);
  assert.equal(progress(5, 20), 25);
  assert.equal(progress(5, 0), 0);
});

test("skipDetails: só o 409 SKIP_NOT_CONFIRMED com from/to vira o aviso de dias pulados", () => {
  const d = { from: "2026-11-01", to: "2026-11-04", days: 4 };
  assert.deepEqual(skipDetails(409, "SKIP_NOT_CONFIRMED", d), d);
  assert.equal(skipDetails(409, "DUPLICATED", d), null);
  assert.equal(skipDetails(422, "SKIP_NOT_CONFIRMED", d), null);
  assert.equal(skipDetails(409, "SKIP_NOT_CONFIRMED", {}), null);
});
