import { test } from "node:test";
import assert from "node:assert/strict";
import {
  onlyActive,
  balanceIn,
  materialIcon,
  statusColor,
  movementTypeLabel,
  movementStatusLabel,
  transactionTypeLabel,
} from "./materials.ts";

test("onlyActive devolve só os almoxarifados ativos", () => {
  const a = {
    warehouses: [
      { code: "1", description: "A", active: true },
      { code: "2", description: "B", active: false },
    ],
    reasons: [],
  };
  assert.deepEqual(
    onlyActive(a).map((x) => x.code),
    ["1"],
  );
  assert.deepEqual(onlyActive(null), []);
});

test("balanceIn lê o saldo do almoxarifado (sem saldo = 0)", () => {
  assert.equal(balanceIn({ stockByWarehouse: { "1": 5 } }, "1"), 5);
  assert.equal(balanceIn({ stockByWarehouse: { "1": 5 } }, "2"), 0);
  assert.equal(balanceIn(undefined, "1"), 0);
});

test("materialIcon e statusColor", () => {
  assert.equal(materialIcon("UNIFORME"), "shirt");
  assert.equal(materialIcon("FERRAMENTA"), "tool");
  assert.equal(materialIcon("EPI"), "helmet");
  assert.equal(materialIcon(), "helmet");
  assert.equal(statusColor("COMPLETED"), " verde");
  assert.equal(statusColor("CANCELLED"), "");
  assert.equal(statusColor("PENDING"), " laranja");
  assert.equal(statusColor("IN_TRANSIT"), " laranja");
});

test("rótulos dos enums da API como a tela mostrava", () => {
  assert.equal(movementTypeLabel("DELIVERY"), "ENTREGA");
  assert.equal(movementTypeLabel("RETURN"), "DEVOLUCAO");
  assert.equal(movementTypeLabel("TRANSFER"), "TRANSPORTE");
  assert.equal(movementTypeLabel("DISPOSAL"), "DESCARTE");
  assert.equal(movementTypeLabel("OUTRO"), "OUTRO");
  assert.equal(movementStatusLabel("PENDING"), "PENDENTE");
  assert.equal(movementStatusLabel("IN_TRANSIT"), "EM_TRANSITO");
  assert.equal(movementStatusLabel("COMPLETED"), "CONCLUIDO");
  assert.equal(movementStatusLabel("CANCELLED"), "CANCELADO");
  assert.equal(transactionTypeLabel("TRANSFER_IN"), "TRANSFERENCIA_ENTRADA");
  assert.equal(transactionTypeLabel("TRANSFER_OUT"), "TRANSFERENCIA_SAIDA");
  assert.equal(transactionTypeLabel("STOCK_IN"), "ENTRADA");
  assert.equal(transactionTypeLabel("ADJUSTMENT"), "AJUSTE");
  assert.equal(transactionTypeLabel("INVENTORY"), "INVENTARIO");
  assert.equal(transactionTypeLabel("DELIVERY"), "ENTREGA");
});
