import { test } from "node:test";
import assert from "node:assert/strict";
import {
  list,
  canApply,
  initialValues,
  valueText,
  applyBody,
  type SupportData,
} from "./maintenance.ts";

const sd: SupportData = {
  options: [],
  situations: ["Férias", "Afastamento"],
  lookups: { schedules: [{ id: 7, code: "1", label: "COMERCIAL" }] },
  rosters: [{ id: 9, label: "12X36" }],
  justifications: [],
};

test("list: escalas ou lookup (vazio se não existe)", () => {
  assert.equal(list(sd, "rosters")[0]?.label, "12X36");
  assert.equal(list(sd, "schedules")[0]?.id, 7);
  assert.deepEqual(list(sd, "nada"), []);
  assert.deepEqual(list(sd), []);
});

test("canApply conforme o tipo", () => {
  const sit = { code: 27, name: "Situação", type: "situation" };
  const desl = { code: 26, name: "Desligamento", type: "situation" };
  const jor = { code: 9, name: "Horário", type: "workday" };
  const txt = { code: 1, name: "Cargo", type: "reference" };
  assert.equal(canApply(undefined, 1, {}), false);
  assert.equal(canApply(txt, 0, { value: "1" }), false);
  assert.equal(canApply(txt, 1, { value: "1" }), true);
  assert.equal(canApply(txt, 1, { value: "" }), false);
  assert.equal(canApply(desl, 1, { end: "2026-01-01" }), true);
  assert.equal(canApply(sit, 1, { end: "2026-01-01" }), false);
  assert.equal(canApply(sit, 1, { start: "2026-01-01", end: "2026-01-02" }), true);
  assert.equal(canApply(jor, 1, { value: "7" }), false);
  assert.equal(canApply(jor, 1, { value: "7", since: "2026-01-01" }), true);
});

test("initialValues", () => {
  assert.match(initialValues({ code: 9, name: "", type: "workday" }, []).since ?? "", /^\d{4}-/);
  assert.deepEqual(initialValues({ code: 0, name: "", type: "category" }, []), { value: "0" });
  assert.deepEqual(initialValues({ code: 0, name: "", type: "boolean" }, []), { value: "true" });
  assert.deepEqual(initialValues({ code: 27, name: "", type: "situation" }, sd.situations), {
    type: "Férias",
  });
  assert.deepEqual(initialValues({ code: 26, name: "", type: "situation" }, sd.situations), {});
  assert.deepEqual(initialValues(undefined, []), {});
});

test("valueText", () => {
  assert.equal(valueText(undefined, {}, sd), "");
  assert.equal(
    valueText({ code: 26, name: "", type: "situation" }, { end: "2026-01-31" }, sd),
    "Desligamento em 31/01/2026",
  );
  assert.equal(
    valueText(
      { code: 9, name: "Horário", type: "workday", list: "schedules" },
      { value: "7", since: "2026-02-01" },
      sd,
    ),
    "Horário → COMERCIAL a partir de 01/02/2026",
  );
  assert.equal(
    valueText({ code: 0, name: "Tipo", type: "category" }, { value: "1" }, sd),
    "Tipo → Horista",
  );
  assert.equal(
    valueText({ code: 13, name: "Reajuste", type: "percent" }, { value: "5" }, sd),
    "Reajuste → 5%",
  );
  assert.equal(
    valueText({ code: 25, name: "Facial", type: "face" }, { value: "false" }, sd),
    "Facial → Não",
  );
});

test("applyBody: campos da tela -> corpo do contrato novo", () => {
  assert.deepEqual(applyBody(9, [1, 2], { value: "7", since: "2026-02-01" }), {
    option: 9,
    personIds: [1, 2],
    value: "7",
    since: "2026-02-01",
    type: undefined,
    start: undefined,
    end: undefined,
    justificationId: undefined,
    notes: undefined,
  });
  const s = applyBody(27, [3], {
    type: "Férias",
    start: "2026-01-01",
    end: "2026-01-30",
    justification: "4",
  });
  assert.equal(s.type, "Férias");
  assert.equal(s.start, "2026-01-01");
  assert.equal(s.end, "2026-01-30");
  assert.equal(s.justificationId, 4);
  assert.equal(s.value, undefined);
});
