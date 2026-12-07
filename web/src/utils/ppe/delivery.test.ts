import { test } from "node:test";
import assert from "node:assert/strict";
import {
  similarityPct,
  faceLinks,
  faceOptions,
  initialWarehouse,
  deliveryRows,
  itemState,
  checkedDeliveryItems,
  warehouseCoverage,
} from "./delivery.ts";

const mat = (id: number, extra: Record<string, unknown> = {}) => ({
  id,
  code: String(id),
  description: "M" + id,
  type: "EPI",
  ...extra,
});

test("busca pelo rosto: vínculos e candidatos", () => {
  assert.equal(similarityPct(0.25), "75%");
  const r = {
    matched: true,
    best: {
      employeeId: 1,
      name: "Ana",
      distance: 0.2,
      links: [
        { employeeId: 10, company: "E1", payrollCode: "7" },
        { employeeId: 11, company: "E2", badge: 99 },
      ],
    },
  };
  const links = faceLinks(r);
  assert.equal(links?.length, 2);
  assert.deepEqual(faceOptions(r, links), [
    { employeeId: 10, name: "Ana", detail: "E1 · Folha 7 · 80%" },
    { employeeId: 11, name: "Ana", detail: "E2 · 99 · 80%" },
  ]);
  const c = {
    matched: false,
    best: null,
    candidates: [
      { employeeId: 1, name: "A", distance: 0.3, badge: 5 },
      { employeeId: 2, name: "B", distance: 0.5 },
    ],
  };
  assert.equal(faceLinks(c), null);
  assert.deepEqual(faceOptions(c, null), [
    { employeeId: 1, name: "A", detail: "70% parecido · Crachá 5" },
  ]);
});

test("initialWarehouse", () => {
  const act = [
    { code: "1", description: "A", active: true },
    { code: "2", description: "B", active: true },
  ];
  assert.equal(initialWarehouse("2", act), "2");
  assert.equal(initialWarehouse("9", act), "");
  assert.equal(initialWarehouse("", [act[0]!]), "1");
});

test("deliveryRows marca o que nunca recebeu ou vence a troca e não repete", () => {
  const rows = deliveryRows(
    [
      { materialId: 1, quantity: 1, replacementDays: 30 },
      { materialId: 2, quantity: 2 },
      { materialId: 3, quantity: 1 },
    ],
    [mat(3), mat(4)],
    new Map([
      [2, { balance: 1, nextReplacement: "2026-12-30" }],
      [3, { balance: 2, nextReplacement: "2026-11-01" }],
    ]),
    new Map([[1, mat(1)]]),
    "2026-11-16",
    "2026-11-23",
  );
  assert.deepEqual(
    rows.map((x) => [x.materialId, x.initiallyChecked, x.situation]),
    [
      [1, true, "nunca recebeu"],
      [2, false, "próxima troca 30/12/2026"],
      [3, true, "troca vencida em 01/11/2026"],
      [4, true, "nunca recebeu"],
    ],
  );
});

test("itens marcados e cobertura do almoxarifado", () => {
  const rows = [
    { materialId: 1, initiallyChecked: true, quantity: 2 },
    { materialId: 2, initiallyChecked: false, quantity: 0 },
  ];
  assert.deepEqual(itemState({}, 2, false, 0), { checked: false, qty: "1" });
  assert.deepEqual(checkedDeliveryItems(rows, {}), [{ materialId: 1, quantity: 2 }]);
  assert.deepEqual(checkedDeliveryItems(rows, { 2: { checked: true, qty: "x" } }), [
    { materialId: 1, quantity: 2 },
    { materialId: 2, quantity: 1 },
  ]);
  const m = new Map([[1, mat(1, { stockByWarehouse: { A: 1 } })]]);
  assert.deepEqual(warehouseCoverage([{ materialId: 1, quantity: 2 }], m, "A"), {
    ok: 0,
    absence: true,
  });
  assert.deepEqual(warehouseCoverage([], m, "A"), { ok: 0, absence: false });
});
