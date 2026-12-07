/* Regras puras dos cadastros do EPI: materiais e perfis por cargo (testadas em registrations.test.ts) */
import type { JobTitle, Material, Profile } from "../../model/ppe";
import type { Row } from "../reports/formats";
import { formatDateBr } from "../format.ts";

/** próximo código livre de material (maior código numérico + 1, com 4 dígitos) */
export const nextMaterialCode = (list: Material[]) =>
  String(Math.max(0, ...list.map((y) => parseInt(y.code, 10) || 0)) + 1).padStart(4, "0");

/** campos do formulário do material (os números ficam como texto enquanto se digita) */
export interface MaterialForm {
  code: string;
  description: string;
  type: string;
  caNumber: string;
  replacementDays: string;
  minimumStock: string;
  unitPrice: string;
  controlsStock: boolean;
  active: boolean;
}

/** material da API -> campos do formulário */
export const materialForm = (x: Material): MaterialForm => ({
  code: x.code,
  description: x.description,
  type: x.type,
  caNumber: x.caNumber ?? "",
  replacementDays: x.replacementDays != null ? String(x.replacementDays) : "",
  minimumStock: String(x.minimumStock ?? 0),
  unitPrice: x.unitPrice != null ? String(x.unitPrice) : "",
  controlsStock: x.controlsStock !== false,
  active: x.active !== false,
});

/** texto digitado -> número (vazio ou não numérico = null) */
export const optionalNumber = (v: string) => {
  const t = v.trim();
  if (!t) return null;
  const n = Number(t);
  return Number.isFinite(n) ? n : null;
};

/** formulário -> corpo do POST/PUT do material (números como número; `caManual` só quando confirmado) */
export const materialBody = (f: MaterialForm, manualCa = false) => ({
  code: f.code,
  description: f.description,
  type: f.type,
  caNumber: f.caNumber,
  replacementDays: optionalNumber(f.replacementDays),
  minimumStock: optionalNumber(f.minimumStock),
  unitPrice: optionalNumber(f.unitPrice),
  controlsStock: f.controlsStock,
  active: f.active,
  ...(manualCa ? { caManual: true } : {}),
});

/**
 * O 422 ao salvar é o "CA fora da base oficial"? A API não manda um código próprio (é BUSINESS_RULE, como o código e a
 * descrição em branco): com código, descrição e CA preenchidos e sem `caManual`, a única regra 422 que sobra é essa.
 */
export const isCaOutsideRegistry = (
  e: { status: number; code: string },
  f: Pick<MaterialForm, "code" | "description" | "caNumber">,
  manualCa: boolean,
) =>
  e.status === 422 &&
  e.code === "BUSINESS_RULE" &&
  !manualCa &&
  !!f.code.trim() &&
  !!f.description.trim() &&
  !!f.caNumber.replace(/\D/g, "");

/** primeira linha de uma lista de endereços arrastada */
export const firstUriLine = (text: string) => text.split("\n")[0]?.trim() ?? "";

/** foto arrastada do ConsultaCA: o src da imagem (se for de fotos_ca) ou o endereço arrastado */
export function droppedPhotoLink(uri: string, html: string) {
  const src = /src="([^"]+)"/.exec(html)?.[1];
  return src && /fotos_ca/.test(src) ? src : uri;
}

/** planilha "itens por cargo": uma linha por item de cada perfil ativo do cargo (cargo sem perfil = linha vazia) */
export function profileSheetRows(
  jobTitles: JobTitle[],
  profiles: Profile[],
  mats: Map<number, Material>,
): Row[] {
  const L: Row[] = [
    [
      "Código do cargo",
      "Cargo",
      "Pessoas no cargo",
      "Perfil",
      "Código do item",
      "Item",
      "Tipo",
      "CA",
      "Validade do CA",
      "Quantidade",
      "Troca (dias)",
      "Estoque atual",
    ],
  ];
  for (const c of jobTitles) {
    const owner = profiles.filter(
      (p) => p.active !== false && p.jobTitles.some((x) => x.jobTitleId === c.id),
    );
    const code = c.code ?? undefined;
    if (!owner.length) {
      L.push([code, c.description, c.activeEmployeeCount, "", "", "", "", "", "", "", "", ""]);
      continue;
    }
    for (const p of owner)
      for (const i of p.materials) {
        const m = mats.get(i.materialId);
        L.push([
          code,
          c.description,
          c.activeEmployeeCount,
          p.description,
          m?.code,
          i.description || m?.description,
          m?.type,
          i.caNumber || m?.caNumber || undefined,
          m?.caValidUntil ? formatDateBr(m.caValidUntil) : "",
          i.quantity,
          i.replacementDays ?? m?.replacementDays ?? "",
          m?.controlsStock ? m.stock : "",
        ]);
      }
  }
  return L;
}
