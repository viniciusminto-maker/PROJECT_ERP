/* Regras puras da entrega/devolução de EPI (testadas em delivery.test.ts) */
import type { Material, ProfileItem, Warehouse } from "../../model/ppe";
import { formatDateBr } from "../format.ts";
import { balanceIn } from "./materials.ts";

/** resposta de POST /api/clocking/recognize (com `search: true`) na busca pelo rosto */
export interface FaceSearchResult {
  matched?: boolean;
  autoConfirm?: boolean | null;
  best?: {
    employeeId: number;
    name: string;
    badge?: number | null;
    distance: number;
    links?: FaceLinks | null;
  } | null;
  candidates?: Array<{ employeeId: number; name: string; badge?: number | null; distance: number }>;
}
export type FaceLinks = Array<{
  employeeId: number;
  name?: string;
  payrollCode?: string | null;
  badge?: number | null;
  companyId?: number | null;
  company?: string | null;
  jobTitle?: string | null;
}>;

/** distância do rosto -> "nn%" parecido */
export const similarityPct = (x: number) => Math.round((1 - x) * 100) + "%";

/** os vínculos da pessoa encontrada (null = nenhum) */
export const faceLinks = (r: FaceSearchResult) => (r.best?.links?.length ? r.best.links : null);

/** opções para escolher: os vínculos da pessoa encontrada ou os rostos mais parecidos */
export function faceOptions(r: FaceSearchResult, empLink: FaceLinks | null) {
  const pct = similarityPct;
  return r.matched && r.best && empLink
    ? empLink.map((x) => ({
        employeeId: Number(x.employeeId),
        name: r.best?.name ?? "",
        detail:
          [x.company, x.payrollCode ? "Folha " + x.payrollCode : x.badge]
            .filter(Boolean)
            .join(" · ") +
          " · " +
          pct(r.best?.distance ?? 1),
      }))
    : (r.candidates ?? [])
        .filter((c) => c.distance <= 0.36)
        .slice(0, 4)
        .map((c) => ({
          employeeId: Number(c.employeeId),
          name: c.name,
          detail: `${pct(c.distance)} parecido${c.badge ? " · Crachá " + c.badge : ""}`,
        }));
}

/** estoque inicial: o lembrado (se ainda ativo) ou o único ativo */
export const initialWarehouse = (remembered: string, activeList: Warehouse[]) =>
  remembered && activeList.some((a) => a.code === remembered)
    ? remembered
    : activeList.length === 1
      ? (activeList[0]?.code ?? "")
      : "";

interface PossessionItem {
  balance: number;
  nextReplacement?: string | null;
}

/**
 * Linhas da entrega: itens do perfil do cargo + os adicionados (sem repetir). Do perfil, vêm marcados os que a pessoa
 * nunca recebeu ou cuja troca vence até `limit`; os adicionados vêm sempre marcados.
 */
export function deliveryRows(
  profile: Array<Pick<ProfileItem, "materialId" | "quantity" | "replacementDays">>,
  extra: Material[],
  possession: Map<number, PossessionItem>,
  mat: Map<number, Material>,
  today: string,
  limit: string,
) {
  const base = [
    ...profile.map((p) => ({
      materialId: p.materialId,
      quantity: p.quantity,
      replacementDays: p.replacementDays,
      fromProfile: true,
    })),
    ...extra.map((m) => ({
      materialId: m.id,
      quantity: 1,
      replacementDays: null as number | null | undefined,
      fromProfile: false,
    })),
  ];
  return base
    .filter((x, i, a) => a.findIndex((y) => y.materialId === x.materialId) === i)
    .map((x) => {
      const ps = possession.get(x.materialId);
      const expires = ps?.nextReplacement;
      const owed = !ps || (!!expires && expires <= limit);
      return {
        ...x,
        m: mat.get(x.materialId),
        initiallyChecked: x.fromProfile ? owed : true,
        situation: !ps
          ? "nunca recebeu"
          : expires
            ? expires < today
              ? `troca vencida em ${formatDateBr(expires)}`
              : `próxima troca ${formatDateBr(expires)}`
            : `tem ${ps.balance}`,
      };
    });
}

export type DeliverySelection = Record<number, { checked: boolean; qty: string }>;

/** marcação/quantidade de um item (o que a pessoa mexeu ou o inicial) */
export const itemState = (sel: DeliverySelection, id: number, initialChecked: boolean, q: number) =>
  sel[id] ?? { checked: initialChecked, qty: String(q || 1) };

/** itens marcados -> `items` do corpo do movimento */
export const checkedDeliveryItems = (
  rows: Array<{ materialId: number; initiallyChecked: boolean; quantity: number }>,
  sel: DeliverySelection,
) =>
  rows
    .filter((x) => itemState(sel, x.materialId, x.initiallyChecked, x.quantity).checked)
    .map((x) => ({
      materialId: x.materialId,
      quantity: Number(itemState(sel, x.materialId, x.initiallyChecked, x.quantity).qty) || 1,
    }));

/** quantos itens controlados o almoxarifado atende e se falta algum */
export function warehouseCoverage(
  controlled: Array<{ materialId: number; quantity: number }>,
  mat: Map<number, Material>,
  code: string,
) {
  const ok = controlled.filter((i) => balanceIn(mat.get(i.materialId), code) >= i.quantity).length;
  const absence = controlled.length > 0 && ok < controlled.length;
  return { ok, absence };
}
