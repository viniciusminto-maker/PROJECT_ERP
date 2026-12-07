import { test } from "node:test";
import assert from "node:assert/strict";
import {
  activateError,
  cancelError,
  countText,
  dateTimeText,
  importRows,
  jobClass,
  photoPercent,
  slug,
  TENANT_STATUS,
  todayLocal,
} from "./format.ts";

test("TENANT_STATUS: toda situação gravada tem texto (restaurado e erro inclusive)", () => {
  for (const s of ["pending", "offline", "closed", "restored", "error", "undone", "activated"])
    assert.ok(TENANT_STATUS[s], s);
  assert.equal(TENANT_STATUS.restored[1], "Restaurado");
  assert.equal(TENANT_STATUS.error[1], "Erro (veja o detalhe)");
});

test("countText e dateTimeText", () => {
  assert.equal(countText(null), "—");
  assert.equal(countText(undefined), "—");
  assert.equal(countText(1234), (1234).toLocaleString("pt-BR"));
  assert.equal(dateTimeText(""), "—");
  assert.equal(dateTimeText(undefined), "—");
});

test("slug gera o identificador", () => {
  assert.equal(slug("Metalúrgica Silva"), "metalurgica_silva");
  assert.equal(slug("  3 Irmãos & Cia "), "c3_irmaos_cia");
  assert.equal(slug("x".repeat(40)).length, 30);
});

test("todayLocal no formato AAAA-MM-DD", () => {
  assert.match(todayLocal(), /^\d{4}-\d{2}-\d{2}$/);
});

test("photoPercent", () => {
  assert.equal(photoPercent(1, 3), 33);
  assert.equal(photoPercent(undefined, 5), 0);
});

test("cancelError valida data, motivo e termo", () => {
  assert.equal(cancelError({ data: "", motivo: "", ciente: false }), "Informe a data.");
  assert.match(cancelError({ data: "2026-11-01", motivo: "curto", ciente: true }), /mínimo 10/);
  assert.equal(
    cancelError({ data: "2026-11-01", motivo: "motivo comprido", ciente: false }),
    "Marque o termo.",
  );
  assert.equal(cancelError({ data: "2026-11-01", motivo: "motivo comprido", ciente: true }), "");
});

test("activateError valida motivo, documento e anexo", () => {
  assert.equal(activateError({ motivo: "", documento: "" }, null), "Escolha o motivo.");
  assert.match(activateError({ motivo: "other", documento: "abc" }, null), /documentação/);
  assert.equal(
    activateError({ motivo: "other", documento: "aditivo 1" }, { size: 9 * 1024 * 1024 }),
    "Anexo maior que 8 MB.",
  );
  assert.equal(activateError({ motivo: "other", documento: "aditivo 1" }, { size: 10 }), "");
});

test("jobClass traduz o status do processamento para a classe da tela", () => {
  assert.equal(jobClass("running"), "rodando");
  assert.equal(jobClass("done"), "ok");
  assert.equal(jobClass("error"), "erro");
});

test("importRows mantém os textos da tela", () => {
  const n = (created: number, existing: number) => ({ created, existing });
  assert.deepEqual(
    importRows({
      simulated: true,
      companies: n(1, 2),
      departments: n(3, 0),
      costCenters: n(0, 4),
      jobs: n(5, 6),
      schedules: n(0, 0),
      employees: { imported: 10, skipped: 2, reasons: ["A", "B"] },
    }),
    [
      ["Empresas", "1 novas, 2 existentes"],
      ["Departamentos", "3 novos, 0 existentes"],
      ["Centros de custo", "0 novos, 4 existentes"],
      ["Cargos", "5 novos, 6 existentes"],
      ["Horários", "0 novos, 0 existentes"],
      ["Funcionários", "10 importados, 2 pulados"],
    ],
  );
});
