/* Regras puras do estoque de EPI: entrada, descarte, transporte, exportação e inventário (testadas em stock.test.ts) */
import type { Reason, SupportData } from "../../model/ppe";

/** quantidade negativa ou abaixo do mínimo fica em vermelho */
export const stockQuantityClass = (m: { quantity: number; minimumStock?: number }) =>
  m.quantity < 0 || (m.minimumStock && m.quantity < m.minimumStock) ? "neg" : "";

/** itens da entrada (só os que têm quantidade); valor unitário vazio = null */
export const entryItems = (
  mats: Array<{ id: number }>,
  q: Record<number, { qty: string; price: string }>,
) =>
  mats
    .filter((m) => q[m.id]?.qty)
    .map((m) => {
      const v = q[m.id]?.price;
      return {
        materialId: m.id,
        quantity: Number(q[m.id]?.qty),
        unitPrice: v ? Number(v) : null,
      };
    });

/** motivo padrão do descarte: o segundo motivo ativo (ou o primeiro) */
export const defaultDisposalReason = (reasons: Reason[]) =>
  String(reasons[1]?.id ?? reasons[0]?.id ?? "");

/** itens do descarte (quantidade > 0), com o motivo de cada um */
export const disposalItems = (
  items: Array<{ id: number }>,
  q: Record<number, { qty: string; reason: string }>,
  defaultReason: string,
) =>
  items
    .filter((m) => Number(q[m.id]?.qty) > 0)
    .map((m) => ({
      materialId: m.id,
      quantity: Number(q[m.id]?.qty),
      reasonId: Number(q[m.id]?.reason || defaultReason) || null,
    }));

/**
 * itens do descarte de quem está com o item (a posse da pessoa): quantidade > 0 e no máximo o saldo que ela tem
 * (o estoque não muda; o item só sai da posse)
 */
export const employeeDisposalItems = (
  possession: Array<{ materialId: number; balance: number }>,
  q: Record<number, { qty: string; reason: string }>,
  defaultReason: string,
) =>
  possession
    .filter((x) => Number(q[x.materialId]?.qty) > 0)
    .map((x) => ({
      materialId: x.materialId,
      quantity: Math.min(Number(q[x.materialId]?.qty), x.balance),
      reasonId: Number(q[x.materialId]?.reason || defaultReason) || null,
    }));

/** corpo do POST /api/ppe/movements de um descarte (fromEmployee = o item está com o colaborador) */
export const disposalBody = (d: {
  personId: number;
  warehouse: string;
  notes: string;
  items: Array<{ materialId: number; quantity: number; reasonId: number | null }>;
  fromEmployee: boolean;
}) => ({
  type: "DISPOSAL" as const,
  personId: d.personId,
  warehouse: d.warehouse,
  notes: d.notes,
  items: d.items,
  fromEmployee: d.fromEmployee,
});

/** itens do transporte (quantidade > 0) */
export const transportItems = (mats: Array<{ id: number }>, q: Record<number, string>) =>
  mats
    .filter((m) => Number(q[m.id]) > 0)
    .map((m) => ({ materialId: m.id, quantity: Number(q[m.id]) }));

/** escopo da exportação do estoque: todos, o almoxarifado da tela ou os marcados */
export type ExportScope = "all" | "warehouse" | "selected";

/** parâmetros do relatório do estoque pelo escopo escolhido */
export const exportParams = (scope: ExportScope, screenWarehouse: string, sel: Set<string>) => ({
  scope,
  warehouse: scope === "warehouse" ? screenWarehouse : "",
  warehouses: scope === "selected" ? [...sel].join(",") : "",
});

/** "código — nome" do almoxarifado (ou só o código, se não achar) */
export function warehouseName(supportData: SupportData, warehouse: string) {
  const a = supportData.warehouses.find((x) => x.code === warehouse);
  return a ? `${a.code} — ${a.description}` : warehouse;
}

/** diferença contado - sistema (null = não contado) */
export const inventoryDiff = (c: string, quantity: number) =>
  c === "" ? null : Number(c) - quantity;
export const diffClass = (diff: number | null) =>
  diff === null || diff === 0 ? "muted" : diff > 0 ? "pos" : "neg";
export const diffText = (diff: number | null) =>
  diff === null ? "—" : diff > 0 ? "+" + diff : diff;
