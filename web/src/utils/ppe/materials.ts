/* Regras puras dos materiais do EPI: almoxarifados ativos, saldo, ícone, cor da etiqueta e os rótulos dos enums (testadas em materials.test.ts) */
import type { Material, SupportData } from "../../model/ppe";

/** só os almoxarifados ativos do apoio */
export const onlyActive = (a: SupportData | null) => (a?.warehouses ?? []).filter((x) => x.active);

/** saldo do material num almoxarifado */
export const balanceIn = (m: Partial<Material> | undefined, a: string) =>
  Number(m?.stockByWarehouse?.[a] ?? 0);

/** ícone do tipo do material (quando não tem foto) */
export const materialIcon = (type?: string) =>
  type === "UNIFORME" ? "shirt" : type === "FERRAMENTA" ? "tool" : "helmet";

/** cor da etiqueta do movimento: concluído verde, cancelado cinza, o resto laranja */
export const statusColor = (st: string) =>
  st === "COMPLETED" ? " verde" : st === "CANCELLED" ? "" : " laranja";

/* A API manda os enums em inglês; a tela continua mostrando os códigos de antes (ENTREGA, EM TRANSITO...). */
const MOVEMENT_TYPE: Record<string, string> = {
  DELIVERY: "ENTREGA",
  RETURN: "DEVOLUCAO",
  TRANSFER: "TRANSPORTE",
  DISPOSAL: "DESCARTE",
};
const MOVEMENT_STATUS: Record<string, string> = {
  PENDING: "PENDENTE",
  IN_TRANSIT: "EM_TRANSITO",
  COMPLETED: "CONCLUIDO",
  CANCELLED: "CANCELADO",
};
const TRANSACTION_TYPE: Record<string, string> = {
  DELIVERY: "ENTREGA",
  RETURN: "DEVOLUCAO",
  DISPOSAL: "DESCARTE",
  TRANSFER_IN: "TRANSFERENCIA_ENTRADA",
  TRANSFER_OUT: "TRANSFERENCIA_SAIDA",
  STOCK_IN: "ENTRADA",
  ADJUSTMENT: "AJUSTE",
  INVENTORY: "INVENTARIO",
};

/** tipo do movimento como a tela mostra (DELIVERY -> ENTREGA) */
export const movementTypeLabel = (t: string) => MOVEMENT_TYPE[t] ?? t;
/** situação do movimento como a tela mostra (IN_TRANSIT -> EM_TRANSITO) */
export const movementStatusLabel = (s: string) => MOVEMENT_STATUS[s] ?? s;
/** tipo da transação de estoque como a tela mostra (TRANSFER_IN -> TRANSFERENCIA_ENTRADA) */
export const transactionTypeLabel = (t: string) => TRANSACTION_TYPE[t] ?? t;
