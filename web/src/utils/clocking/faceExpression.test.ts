import { test } from "node:test";
import assert from "node:assert/strict";
import { measure, score, type Pt } from "./faceExpression.ts";

test("nota: sorriso eleva, tristeza derruba", () => {
  const base = { sobraRel: 0.25, rugaRel: 0.27, olhoRel: 0.09, sobRel: 0.29 };
  const happy = score({ ...base, sorriso: 0.12 });
  const neutral = score({ ...base, sorriso: 0 });
  const sad = score({ ...base, sorriso: -0.1 });
  assert.ok(happy.serenity > neutral.serenity);
  assert.ok(neutral.serenity > sad.serenity);
  assert.equal(happy.smileScore, 1);
});

test("medir: precisa dos 68 pontos e da caixa", () => {
  assert.equal(measure(undefined, 100), null);
  assert.equal(measure([{ x: 0, y: 0 }], 100), null);
  const pts: Pt[] = Array.from({ length: 68 }, (_, i) => ({ x: i, y: i % 7 }));
  const m = measure(pts, 120, 0.9);
  assert.ok(m);
  assert.equal(m.fonte, "WEB");
  assert.equal(m.regua, 2);
  assert.ok(m.serenidade !== undefined && m.serenidade >= 0 && m.serenidade <= 100);
});
