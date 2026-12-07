/* Cálculos puros da tela de cadastro de pessoa (novo ou edição): blocos, resumos, o que falta e textos do CPF repetido */
import { EMPTY_RECORD, type PersonRecord } from "./rules.ts";

/** tabelas que aceitam item novo pelo "+" (tipo de POST /api/lookups/{type} = chave de GET /api/lookups) e o rótulo */
export const NEW_ITEMS: Record<string, string> = {
  departments: "departamento",
  costCenters: "centro de custo",
  jobTitles: "cargo",
  calendars: "calendário",
  locations: "localização",
};
/** blocos do cadastro (cadastro-facil.js do painel atual): 1 Pessoa · 2 Trabalho · 3 Jornada · 4 Contato */
export const BLOCKS = [
  { t: "Pessoa", ico: "ti-user", sub: "Nome, foto, CPF, PIS, crachá e folha" },
  { t: "Trabalho", ico: "ti-briefcase", sub: "Admissão, empresa, departamento e cargo" },
  { t: "Jornada", ico: "ti-clock-hour-4", sub: "Horário, parâmetro e tolerâncias" },
  { t: "Contato", ico: "ti-phone", sub: "Telefones e e-mail · férias e afastamentos" },
];
/** campos obrigatórios de cada bloco (só para o "falta N" do cabeçalho e para abrir o bloco com problema) */
export const BLOCK_FIELDS = [
  ["name", "sex", "badge", "payrollCode"],
  ["admissionDate", "companyCode", "departmentCode", "costCenterCode", "jobTitleCode"],
  ["scheduleCode", "parameterCode", "lateToleranceCode", "overtimeToleranceCode", "monthlyHours"],
  ["phoneAreaCode", "mobileAreaCode"],
];
export type Photo = { dataUrl: string } | { remover: true } | null;
/** GET /api/persons/cpfLinks: outros cadastros ativos com o mesmo CPF */
export type CpfLink = {
  id?: number;
  name?: string;
  badge?: number | string | null;
  company?: string | null;
  dualLink?: boolean;
  linkNumber?: string | null;
};
export type UnnumberedLink = {
  badge: number | string | null;
  company?: string | null;
  suggestedLinkNumber: number | null;
};
export interface OtherCpfs {
  others: Array<CpfLink>;
  suggestedLinkNumber?: number | null;
  withoutNumber?: Array<UnnumberedLink>;
}
/** item de GET /api/lookups */
type Lookup = { id: number; code?: string | null; label: string };
type Txt = (k: string) => string;

/** /persons/new e /persons/:pk: só número vira chave */
export const routePk = (pk: string | undefined): number | null =>
  pk && /^\d+$/.test(pk) ? Number(pk) : null;

/** GET /api/persons/suggestions (PersonSuggestionsDTO) */
export interface PersonSuggestions {
  companyCode?: string | null;
  departmentCode?: string | null;
  costCenterCode?: string | null;
  jobTitleCode?: string | null;
  scheduleCode?: string | null;
  parameterCode?: string | null;
  calendarCode?: string | null;
  lateToleranceCode?: string | null;
  overtimeToleranceCode?: string | null;
  badge?: string | null;
  payrollCode?: string | null;
  monthlyHours?: number | null;
  phoneAreaCode?: string | null;
  mobileAreaCode?: string | null;
}

/** colaborador NOVO: sugestões da base (próximo crachá livre e valores mais usados), só as preenchidas, como texto
 *  nos campos do formulário */
export function suggestionRecord(suggestions: PersonSuggestions | undefined): PersonRecord {
  const src = (suggestions ?? {}) as Record<string, unknown>;
  const s: PersonRecord = {};
  for (const k of Object.keys(EMPTY_RECORD)) {
    const v = src[k];
    if (v !== null && v !== undefined && v !== "") s[k] = String(v);
  }
  return s;
}

/** blocos com campo obrigatório vazio (o horário não conta para professor) */
export const blocksWithAbsence = (record: PersonRecord): number[] =>
  BLOCK_FIELDS.map((l, i) =>
    l.some(
      (k) => !(k === "scheduleCode" && record.category === "3") && !String(record[k] ?? "").trim(),
    )
      ? i
      : -1,
  ).filter((i) => i >= 0);

/** há algo a salvar: dados diferentes do que veio da API ou foto nova/removida */
export const isDirty = (record: PersonRecord, original: PersonRecord, photo: Photo): boolean =>
  JSON.stringify(record) !== JSON.stringify(original) || !!photo;

/** imagem mostrada: a nova (escolhida/tirada), nenhuma (vai remover) ou a atual */
export const photoSource = (photo: Photo, currentPhoto: string | null): string | null =>
  photo && "dataUrl" in photo ? photo.dataUrl : photo ? null : currentPhoto;

/** item da tabela (lookup) cujo código (ou id) é o valor do campo */
export const lookupItem = <T extends Lookup>(
  items: T[] | undefined,
  value: string,
): T | undefined => (items ?? []).find((x) => String(x.code ?? x.id) === value);

export const lookupLabel = (it: Lookup | undefined): string =>
  it ? `${it.code} · ${it.label}` : "";

export const isoToBr = (d: string) => (d ? d.split("-").reverse().join("/") : "");

/** resumo de cada bloco recolhido (o que já foi preenchido) */
export const blockSummaries = (txt: Txt, option: (k: string, type: string) => string): string[] =>
  [
    [
      txt("name"),
      txt("cpf") && "CPF " + txt("cpf"),
      txt("badge") && "Crachá " + txt("badge"),
      txt("payrollCode") && "Folha " + txt("payrollCode"),
    ],
    [
      txt("admissionDate") && "Admissão " + isoToBr(txt("admissionDate")),
      option("companyCode", "companies"),
      option("jobTitleCode", "jobTitles"),
    ],
    [
      option("scheduleCode", "schedules"),
      txt("parameterCode") && "Parâmetro " + option("parameterCode", "parameters"),
    ],
    [
      txt("mobile") && `(${txt("mobileAreaCode")}) ${txt("mobile")}`,
      txt("phone") && `(${txt("phoneAreaCode")}) ${txt("phone")}`,
      txt("email"),
    ],
  ].map((l) => l.filter(Boolean).join(" · "));

/** quantos campos obrigatórios faltam no bloco (+1 no bloco Jornada: cadastro novo com escala sem escolher a escala) */
export const missingInBlock = (
  i: number,
  txt: Txt,
  teacher: boolean,
  pk: number | null,
  newWorkday: { type: string; rosterId: string },
): number =>
  (BLOCK_FIELDS[i] ?? []).filter((k) => !(k === "scheduleCode" && teacher) && !txt(k).trim())
    .length +
  (i === 2 && !pk && !teacher && newWorkday.type === "E" && !newWorkday.rosterId ? 1 : 0);

/** campo do cadastro que recebe o item recém-criado pelo "+" */
export const newItemField = (type: string): string =>
  (
    ({
      departments: "departmentCode",
      costCenters: "costCenterCode",
      jobTitles: "jobTitleCode",
      calendars: "calendarCode",
      locations: "locationCode",
    }) as Record<string, string>
  )[type] ?? type;

/** onde o CPF já está cadastrado: "empresa (crachá N, vínculo V)", separados por vírgula */
export const otherCpfPlaces = (others: CpfLink[]): string =>
  others
    .map(
      (o) =>
        `${o.company || "empresa"} (crachá ${o.badge}${o.linkNumber ? ", vínculo " + o.linkNumber : ""})`,
    )
    .join(", ");

/** os outros cadastros que também precisam do nº de vínculo */
export const otherCpfPending = (withoutNumber: UnnumberedLink[] | undefined): string =>
  withoutNumber?.length
    ? ` O outro cadastro também precisa de duplo vínculo: ${withoutNumber.map((o) => `crachá ${o.badge} com o nº ${o.suggestedLinkNumber}`).join(" e ")}.`
    : "";
