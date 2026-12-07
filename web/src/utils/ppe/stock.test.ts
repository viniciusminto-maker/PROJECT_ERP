import { test } from "node:test";
import assert from "node:assert/strict";
import {
  stockQuantityClass,
  entryItems,
  defaultDisposalReason,
  disposalItems,
  employeeDisposalItems,
  disposalBody,
  transportItems,
  exportParams,
  warehouseName,
  inventoryDiff,
  diffClass,
  diffText,
} from "./stock.ts";

const mat = (id: number) => ({ id, code: String(id), description: "M" + id, type: "EPI" });
const reason = (id: number) => ({
  id,
  code: String(id),
  description: "R",
  type: 3,
  active: true,
});

test("stockQuantityClass", () => {
  assert.equal(stockQuantityClass({ quantity: -1 }), "neg");
  assert.equal(stockQuantityClass({ quantity: 2, minimumStock: 3 }), "neg");
  assert.equal(stockQuantityClass({ quantity: 3, minimumStock: 3 }), "");
  assert.equal(stockQuantityClass({ quantity: 0, minimumStock: 0 }), "");
});

test("itens da entrada, do descarte e do transporte", () => {
  assert.deepEqual(
    entryItems([mat(1), mat(2)], { 1: { qty: "3", price: "" }, 2: { qty: "", price: "5" } }),
    [{ materialId: 1, quantity: 3, unitPrice: null }],
  );
  assert.deepEqual(entryItems([mat(1)], { 1: { qty: "2", price: "12.5" } }), [
    { materialId: 1, quantity: 2, unitPrice: 12.5 },
  ]);
  assert.equal(defaultDisposalReason([reason(7), reason(8)]), "8");
  assert.equal(defaultDisposalReason([reason(7)]), "7");
  assert.equal(defaultDisposalReason([]), "");
  assert.deepEqual(
    disposalItems(
      [mat(1), mat(2)],
      { 1: { qty: "2", reason: "" }, 2: { qty: "0", reason: "" } },
      "8",
    ),
    [{ materialId: 1, quantity: 2, reasonId: 8 }],
  );
  assert.deepEqual(transportItems([mat(1), mat(2)], { 2: "4" }), [{ materialId: 2, quantity: 4 }]);
});

test("exportParams e warehouseName", () => {
  assert.deepEqual(exportParams("warehouse", "1", new Set()), {
    scope: "warehouse",
    warehouse: "1",
    warehouses: "",
  });
  assert.deepEqual(exportParams("selected", "1", new Set(["2", "3"])), {
    scope: "selected",
    warehouse: "",
    warehouses: "2,3",
  });
  assert.deepEqual(exportParams("all", "1", new Set(["2"])), {
    scope: "all",
    warehouse: "",
    warehouses: "",
  });
  const s = { warehouses: [{ code: "1", description: "Central", active: true }], reasons: [] };
  assert.equal(warehouseName(s, "1"), "1 — Central");
  assert.equal(warehouseName(s, "9"), "9");
});

test("diferença do inventário", () => {
  assert.equal(inventoryDiff("", 5), null);
  assert.equal(inventoryDiff("7", 5), 2);
  assert.equal(diffClass(null), "muted");
  assert.equal(diffClass(0), "muted");
  assert.equal(diffClass(2), "pos");
  assert.equal(diffClass(-1), "neg");
  assert.equal(diffText(null), "—");
  assert.equal(diffText(2), "+2");
  assert.equal(diffText(-1), -1);
});

test("descarte de quem está com o item: no máximo o saldo, e o corpo leva fromEmployee", () => {
  const posse = [
    { materialId: 7, balance: 2 },
    { materialId: 9, balance: 1 },
  ];
  assert.deepEqual(
    employeeDisposalItems(
      posse,
      { 7: { qty: "5", reason: "" }, 9: { qty: "0", reason: "3" } },
      "8",
    ),
    [{ materialId: 7, quantity: 2, reasonId: 8 }],
  );
  const items = [{ materialId: 7, quantity: 2, reasonId: 8 }];
  assert.deepEqual(
    disposalBody({ personId: 5, warehouse: "1", notes: "", items, fromEmployee: true }),
    {
      type: "DISPOSAL",
      personId: 5,
      warehouse: "1",
      notes: "",
      items,
      fromEmployee: true,
    },
  );
  assert.equal(
    disposalBody({ personId: 5, warehouse: "1", notes: "", items, fromEmployee: false })
      .fromEmployee,
    false,
  );
});
