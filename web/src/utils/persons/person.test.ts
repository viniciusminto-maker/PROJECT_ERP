import { test } from "node:test";
import assert from "node:assert/strict";
import {
  routePk,
  suggestionRecord,
  blocksWithAbsence,
  isDirty,
  photoSource,
  lookupItem,
  lookupLabel,
  isoToBr,
  blockSummaries,
  missingInBlock,
  newItemField,
  otherCpfPlaces,
  otherCpfPending,
} from "./person.ts";

test("routePk só aceita número", () => {
  assert.equal(routePk("12"), 12);
  assert.equal(routePk("new"), null);
  assert.equal(routePk(""), null);
  assert.equal(routePk(undefined), null);
});

test("suggestionRecord leva os campos da API para o formulário, descarta vazios e converte em texto", () => {
  assert.deepEqual(
    suggestionRecord({
      badge: "7",
      payrollCode: "7",
      companyCode: "1",
      departmentCode: null,
      jobTitleCode: "",
      monthlyHours: 220,
      phoneAreaCode: "11",
    }),
    { badge: "7", payrollCode: "7", companyCode: "1", monthlyHours: "220", phoneAreaCode: "11" },
  );
  assert.deepEqual(suggestionRecord(undefined), {});
});

test("blocksWithAbsence aponta os blocos com obrigatório vazio", () => {
  const full = {
    name: "A",
    sex: "M",
    badge: "1",
    payrollCode: "1",
    admissionDate: "2026-01-01",
    companyCode: "1",
    departmentCode: "1",
    costCenterCode: "1",
    jobTitleCode: "1",
    scheduleCode: "1",
    parameterCode: "1",
    lateToleranceCode: "1",
    overtimeToleranceCode: "1",
    monthlyHours: "220",
    phoneAreaCode: "11",
    mobileAreaCode: "11",
  };
  assert.deepEqual(blocksWithAbsence(full), []);
  assert.deepEqual(blocksWithAbsence({ ...full, name: " ", mobileAreaCode: "" }), [0, 3]);
  assert.deepEqual(blocksWithAbsence({ ...full, scheduleCode: "" }), [2]);
  assert.deepEqual(blocksWithAbsence({ ...full, scheduleCode: "", category: "3" }), []);
});

test("isDirty e photoSource", () => {
  assert.equal(isDirty({ a: "1" }, { a: "1" }, null), false);
  assert.equal(isDirty({ a: "1" }, { a: "2" }, null), true);
  assert.equal(isDirty({ a: "1" }, { a: "1" }, { remover: true }), true);
  assert.equal(photoSource({ dataUrl: "data:x" }, "blob:a"), "data:x");
  assert.equal(photoSource({ remover: true }, "blob:a"), null);
  assert.equal(photoSource(null, "blob:a"), "blob:a");
});

test("lookupItem, lookupLabel e isoToBr", () => {
  const items = [
    { id: 5, code: "10", label: "Alfa" },
    { id: 6, label: "Beta" },
  ];
  assert.equal(lookupItem(items, "10")?.id, 5);
  assert.equal(lookupItem(items, "6")?.id, 6);
  assert.equal(lookupItem(undefined, "6"), undefined);
  assert.equal(lookupLabel(items[0]), "10 · Alfa");
  assert.equal(lookupLabel(undefined), "");
  assert.equal(isoToBr("2026-03-09"), "09/03/2026");
  assert.equal(isoToBr(""), "");
});

test("blockSummaries junta o que foi preenchido", () => {
  const rec: Record<string, string> = {
    name: "Ana",
    cpf: "123",
    badge: "",
    payrollCode: "9",
    admissionDate: "2026-01-02",
    mobile: "999",
    mobileAreaCode: "11",
    email: "a@b.c",
  };
  const txt = (k: string) => rec[k] ?? "";
  const option = (k: string, type: string) => (k === "companyCode" ? `1 · ${type}` : "");
  assert.deepEqual(blockSummaries(txt, option), [
    "Ana · CPF 123 · Folha 9",
    "Admissão 02/01/2026 · 1 · companies",
    "",
    "(11) 999 · a@b.c",
  ]);
});

test("missingInBlock conta os vazios e a escala do cadastro novo", () => {
  const txt = (k: string) => (k === "parameterCode" ? "1" : "");
  const h = { type: "H", rosterId: "" };
  const e = { type: "E", rosterId: "" };
  assert.equal(missingInBlock(2, txt, false, 1, h), 4);
  assert.equal(missingInBlock(2, txt, true, 1, h), 3);
  assert.equal(missingInBlock(2, txt, false, null, e), 5);
  assert.equal(missingInBlock(2, txt, false, null, { type: "E", rosterId: "3" }), 4);
  assert.equal(missingInBlock(3, txt, false, null, e), 2);
  assert.equal(missingInBlock(9, txt, false, null, e), 0);
});

test("newItemField e textos do CPF repetido", () => {
  assert.equal(newItemField("costCenters"), "costCenterCode");
  assert.equal(newItemField("locations"), "locationCode");
  assert.equal(newItemField("companies"), "companies");
  assert.equal(
    otherCpfPlaces([
      { company: "Alfa", badge: 3, linkNumber: "1" },
      { badge: 4, linkNumber: "" },
    ]),
    "Alfa (crachá 3, vínculo 1), empresa (crachá 4)",
  );
  assert.equal(otherCpfPending(undefined), "");
  assert.equal(otherCpfPending([]), "");
  assert.equal(
    otherCpfPending([
      { badge: 3, suggestedLinkNumber: 1 },
      { badge: 4, suggestedLinkNumber: 2 },
    ]),
    " O outro cadastro também precisa de duplo vínculo: crachá 3 com o nº 1 e crachá 4 com o nº 2.",
  );
});
