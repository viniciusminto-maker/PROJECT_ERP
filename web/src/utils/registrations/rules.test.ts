import { test } from "node:test";
import assert from "node:assert/strict";
import {
  decimalOrNull,
  intOrNull,
  isValidCnpj,
  isValidCpfDoc,
  isMovable,
  hhmm,
  workdayOfDay,
  maskDocument,
  maskTime,
  normalizeTime,
  pctOk,
  rosterPreview,
} from "./rules.ts";

test("máscara e normalização de hora", () => {
  assert.equal(maskTime("0800"), "08:00");
  assert.equal(maskTime("123456", true), "1234:56");
  assert.equal(normalizeTime("8"), "08:00");
  assert.equal(normalizeTime("8:30"), "08:30");
  assert.equal(normalizeTime("24:00"), null);
  assert.equal(normalizeTime("99:59", true), "99:59");
  assert.equal(normalizeTime(""), "");
  assert.equal(hhmm(2490), "41:30");
});

test("CNPJ numérico e alfanumérico, CPF e máscara do documento", () => {
  assert.equal(isValidCnpj("11222333000181"), true);
  assert.equal(isValidCnpj("11222333000182"), false);
  assert.equal(isValidCnpj("12ABC34501DE35"), true); // exemplo oficial do CNPJ alfanumérico (Receita Federal)
  assert.equal(isValidCpfDoc("52998224725"), true);
  assert.equal(isValidCpfDoc("11111111111"), false);
  assert.deepEqual(maskDocument("CNPJ", "12abc34501de35"), {
    texto: "12.ABC.345/01DE-35",
    puro: "12ABC34501DE35",
  });
  assert.equal(maskDocument("CPF", "52998224725").texto, "529.982.247-25");
});

test("jornada do dia com marcação no dia seguinte", () => {
  const commercial = {
    index: 1,
    type: "workday",
    start: "08:00",
    mealStart: "12:00",
    mealEnd: "13:00",
    end: "17:00",
  };
  assert.equal(workdayOfDay(commercial), 480);
  const night = {
    index: 2,
    type: "workday",
    start: "22:00",
    mealStart: "02:00",
    mealStartDay: 2,
    mealEnd: "03:00",
    mealEndDay: 2,
    end: "06:00",
    endDay: 2,
  };
  assert.equal(workdayOfDay(night), 420);
  assert.equal(workdayOfDay({ ...night, mealStartDay: 1 }), null); // fora de ordem
  assert.equal(workdayOfDay({ index: 0, type: "weeklyRest" }), undefined);
});

test("prévia da escala 12x36", () => {
  const p = rosterPreview(
    "2026-11-01",
    [{ type: "T" }, { type: "D" }],
    new Date("2026-11-10T12:00"),
  );
  assert.equal(p.length, 14);
  assert.equal(p[0]?.type, "D"); // 10/11 é o 10º dia do ciclo (índice 9, ímpar)
  assert.equal(p[1]?.type, "T");
});

test("feriado móvel e percentual de hora extra", () => {
  assert.equal(isMovable("SEXTA-FEIRA SANTA"), true);
  assert.equal(isMovable("Paixão de Cristo"), true);
  assert.equal(isMovable("NATAL"), false);
  assert.equal(pctOk("50"), true);
  assert.equal(pctOk("40"), false);
  assert.equal(pctOk(""), false);
});

test("intOrNull e decimalOrNull convertem os campos da tela para a API", () => {
  assert.equal(intOrNull("12"), 12);
  assert.equal(intOrNull(" 7 "), 7);
  assert.equal(intOrNull(""), null);
  assert.equal(intOrNull(null), null);
  assert.equal(intOrNull("x"), null);
  assert.equal(intOrNull(5), 5);
  assert.equal(decimalOrNull("1,60"), 1.6);
  assert.equal(decimalOrNull("2.5"), 2.5);
  assert.equal(decimalOrNull(""), null);
  assert.equal(decimalOrNull(undefined), null);
  assert.equal(decimalOrNull(1.5), 1.5);
  assert.equal(decimalOrNull("abc"), -1);
});
