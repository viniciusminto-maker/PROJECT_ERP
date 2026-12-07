import { test } from "node:test";
import assert from "node:assert/strict";
import {
  isFiniteNumber,
  n1,
  n0,
  hhmm,
  color,
  bandName,
  trend,
  iso,
  weekday,
  dialogText,
  crop,
  nr1DataQuery,
} from "./nr1.ts";

test("números e faixas do índice", () => {
  assert.equal(isFiniteNumber(3), true);
  assert.equal(isFiniteNumber(null), false);
  assert.equal(isFiniteNumber("x"), false);
  assert.equal(n1(null), "—");
  assert.equal(
    n1(72.25),
    (72.25).toLocaleString("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 }),
  );
  assert.equal(n0(undefined), "—");
  assert.equal(n0(4.6), "5");
  assert.equal(color(null), "#94a3b8");
  assert.equal(color(95), "#10b981");
  assert.equal(color(70), "#f59e0b");
  assert.equal(color(10), "#ef4444");
  assert.equal(bandName(undefined), "Favorável");
  assert.equal(bandName(85), "Atenção");
  assert.equal(bandName(40), "Muito alto");
});

test("tendência, datas e janela", () => {
  assert.equal(trend({ state: "WORSENING" }).txt, "piorando");
  assert.equal(trend({ state: "IMPROVING" }).ico, "▲");
  assert.equal(trend({ state: "STABLE" }).txt, "estável");
  assert.equal(trend(null).txt, "sem histórico");
  assert.equal(trend({ state: "outro" }).ico, "·");
  assert.equal(iso(new Date(2026, 0, 5)), "2026-01-05");
  assert.equal(weekday("2026-11-16"), "Segunda");
  assert.equal(hhmm(""), "");
  assert.equal(hhmm("invalida"), "");
  assert.equal(dialogText(undefined), "");
  assert.equal(dialogText({ mode: "day", from: "2026-11-01", to: "2026-11-01" }), "dia 01/11/2026");
  assert.equal(
    dialogText({ mode: "day", from: "2026-11-01", to: "2026-11-05" }),
    "período 01/11/2026 a 05/11/2026",
  );
  assert.match(dialogText({ mode: "24h" }), /^últimas 24 h/);
  assert.match(dialogText({ mode: "24h", hours: 12 }), /^últimas 12 h/);
});

test("parâmetros do monitor no contrato novo", () => {
  const base = {
    from: "2026-11-01",
    to: "2026-11-05",
    window: "day" as const,
    companyId: "",
    departmentId: "",
    jobTitleId: "",
    personId: "",
  };
  assert.deepEqual(nr1DataQuery(base), { from: "2026-11-01", to: "2026-11-05", window: "day" });
  assert.deepEqual(
    nr1DataQuery({
      ...base,
      window: "24h",
      companyId: "1",
      departmentId: "2",
      jobTitleId: "3",
      personId: "4",
    }),
    {
      from: "2026-11-01",
      to: "2026-11-05",
      window: "24h",
      companyId: "1",
      departmentId: "2",
      jobTitleId: "3",
      personId: "4",
    },
  );
});

test("recortes de período", () => {
  const hoje = iso(new Date());
  assert.deepEqual(crop("hoje"), [hoje, hoje]);
  const [i7, f7] = crop("7");
  assert.equal(f7, hoje);
  assert.equal(
    Math.round((new Date(f7 + "T12:00").getTime() - new Date(i7 + "T12:00").getTime()) / 864e5),
    6,
  );
  assert.equal(crop("ano")[0], `${new Date().getFullYear()}-01-01`);
  const [is] = crop("semana");
  assert.equal(new Date(is + "T12:00").getDay(), 1);
});
