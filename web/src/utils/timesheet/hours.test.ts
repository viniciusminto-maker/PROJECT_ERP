import { test } from "node:test";
import assert from "node:assert/strict";
import { findOption, adjustOvernight, isTimeOk, parseTimes, normTime, select } from "./hours.ts";

test("normHora e horaOk aceitam os formatos digitados", () => {
  assert.equal(normTime("0800"), "08:00");
  assert.equal(normTime("800"), "08:00");
  assert.equal(normTime("2400"), null);
  assert.equal(isTimeOk("8"), "08:00");
  assert.equal(isTimeOk("8:5"), "08:05");
  assert.equal(isTimeOk("17:30"), "17:30");
  assert.equal(isTimeOk("99"), null);
});

test("lerHoras: hora menor que a anterior passa para o dia seguinte", () => {
  assert.deepEqual(parseTimes("22:00 0200"), {
    times: [
      { time: "22:00", dayOffset: 0 },
      { time: "02:00", dayOffset: 1 },
    ],
  });
  assert.deepEqual(parseTimes("0800,1200;13 17"), {
    times: [
      { time: "08:00", dayOffset: 0 },
      { time: "12:00", dayOffset: 0 },
      { time: "13:00", dayOffset: 0 },
      { time: "17:00", dayOffset: 0 },
    ],
  });
  assert.ok("error" in parseTimes("08:00 xx"));
});

test("ajustarMadrugada: madrugada depois de batida da noite é do dia seguinte", () => {
  assert.deepEqual(adjustOvernight([{ time: "02:00", dayOffset: 0 }], ["22:00"]), [
    { time: "02:00", dayOffset: 1 },
  ]);
  assert.deepEqual(adjustOvernight([{ time: "02:00", dayOffset: 0 }], ["08:00"]), [
    { time: "02:00", dayOffset: 0 },
  ]);
});

test("acharOpcao por código, por nome e ambíguo", () => {
  const l = [
    { value: "1", code: 1, name: "Comercial" },
    { value: "2", code: 2, name: "Comercial sábado" },
    { value: "3", code: 3, name: "Noturno" },
  ];
  assert.equal((findOption(l, "2 – Comercial sábado") as { value: string }).value, "2");
  assert.equal((findOption(l, "notur") as { value: string }).value, "3");
  assert.equal(findOption(l, "comercial"), "multiple");
  assert.equal(findOption(l, "xyz"), null);
});

test("selecionar com Shift marca o intervalo", () => {
  const days = ["2026-11-01", "2026-11-02", "2026-11-03", "2026-11-04"];
  const s = select(new Set(["2026-11-01"]), days, "2026-11-03", "2026-11-01", true);
  assert.deepEqual([...s].sort(), ["2026-11-01", "2026-11-02", "2026-11-03"]);
  assert.deepEqual([...select(s, days, "2026-11-02", null, false)].sort(), [
    "2026-11-01",
    "2026-11-03",
  ]);
});
