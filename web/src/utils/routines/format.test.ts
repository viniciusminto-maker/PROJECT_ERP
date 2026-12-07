import { test } from "node:test";
import assert from "node:assert/strict";
import { todayIso, companyName } from "./format.ts";

test("todayIso em AAAA-MM-DD local", () => {
  const d = new Date();
  assert.match(todayIso(), /^\d{4}-\d{2}-\d{2}$/);
  assert.equal(Number(todayIso().slice(8, 10)), d.getDate());
});

test("companyName com e sem código", () => {
  assert.equal(companyName({ code: 3, name: "Matriz" }), "3 – Matriz");
  assert.equal(companyName({ code: 0, name: "Zero" }), "0 – Zero");
  assert.equal(companyName({ name: "Filial" }), "Filial");
});
