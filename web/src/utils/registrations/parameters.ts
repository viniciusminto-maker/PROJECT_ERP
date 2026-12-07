/* Regras puras, tipos e listas fixas do cadastro de Parâmetros (testadas em parameters.test.ts) */
import { intOrNull, pctOk } from "./rules.ts";

/** item de GET /api/registrations/parameters (ParameterSummaryDTO) */
export interface PairList {
  id: number;
  code: number;
  description: string;
  activeEmployeeCount?: number;
}
export type Screen =
  | { t: "lista" }
  | { t: "simples"; id: number | null }
  | { t: "completo"; id: number; duplicar: boolean };

/* ================= ASSISTENTE ================= */
/** modalidades (`mode` da API) */
export const MODES = [
  {
    id: "bank",
    tag: "Opção 1",
    titulo: "Banco de horas",
    desc: "As horas excedentes viram crédito para folgas futuras, em vez de pagamento.",
  },
  {
    id: "overtime",
    tag: "Opção 2",
    titulo: "Hora extra",
    desc: "As horas excedentes são pagas na folha com o adicional que você definir.",
  },
  {
    id: "compensation",
    tag: "Opção 3",
    titulo: "Compensação mensal",
    desc: "Créditos e débitos se compensam dentro do mês; o saldo é tratado no fechamento.",
  },
];
/** domingos e feriados no banco de horas (`weeklyRestBank` da API) */
export const OP_BANK = [
  {
    id: "overtime100",
    titulo: "Pagar como hora extra 100%",
    desc: "Domingos e feriados saem do banco e são pagos em folha com adicional de 100%.",
    ex: "1h trabalhada = 1h paga em dobro",
  },
  {
    id: "bank100",
    titulo: "Banco de horas 100%",
    desc: "Vai para o banco com acréscimo de 100%.",
    ex: "1h trabalhada = 2h no banco",
  },
  {
    id: "bank",
    titulo: "Banco de horas 1:1",
    desc: "Vai para o banco na mesma proporção dos outros dias.",
    ex: "1h trabalhada = 1h no banco",
  },
];
/** domingos e feriados na compensação (`weeklyRestCompensation` da API) */
export const OP_COMP = [
  {
    id: "pay100",
    titulo: "Pagar 100%",
    desc: "Domingos e feriados ficam fora da compensação e são pagos com adicional de 100%.",
    ex: "1h trabalhada = 1h paga em dobro",
  },
  {
    id: "compensation",
    titulo: "Compensar 1:1",
    desc: "Entram na compensação do mês como qualquer outro dia.",
    ex: "1h trabalhada = 1h de crédito",
  },
];
/** percentuais de hora extra (`percentages` da API) */
export const PERCENT_FIELDS = [
  { k: "weekdays", rot: "Segunda a sexta", dica: "Dias úteis", rapidos: ["50", "60", "70"] },
  {
    k: "saturday",
    rot: "Sábado",
    dica: "Quando não faz parte da jornada",
    rapidos: ["50", "60", "100"],
  },
  {
    k: "sunday",
    rot: "Domingos e feriados",
    dica: "Descanso semanal e feriados",
    rapidos: ["100", "150", "200"],
  },
] as const;
/** GET /api/registrations/parameters/{id}/simple (SimpleParameterDTO) */
export interface Simple {
  id?: number;
  code?: number | string;
  description: string;
  activeEmployeeCount?: number;
  /** bank | overtime | compensation | other */
  mode: string | null;
  currentDescription?: string;
  percentages: Record<string, string>;
  weeklyRestBank: string;
  weeklyRestCompensation: string;
}

/** modalidade reconhecida pelo assistente (as demais contam como "personalizada") */
export const wizardMode = (a: Simple) =>
  ["bank", "overtime", "compensation"].includes(a.mode ?? "") ? a.mode : null;

/** percentuais vindos do servidor, com os padrões quando faltam */
export const wizardPct = (a: Simple) => ({
  weekdays: String(a.percentages?.weekdays ?? "50"),
  saturday: String(a.percentages?.saturday ?? "60"),
  sunday: String(a.percentages?.sunday ?? "100"),
});

/** corpo do POST/PUT /api/registrations/parameters/.../simple (SimpleParameterSaveDTO) */
export const wizardBody = (
  mode: string | null,
  pct: Record<string, string>,
  dsrBank: string,
  dsrComp: string,
  description: string | undefined,
) => ({
  mode,
  percentages: Object.fromEntries(
    PERCENT_FIELDS.map((c) => [
      c.k,
      pct[c.k] === undefined || pct[c.k] === "" ? null : Number(pct[c.k]),
    ]),
  ),
  weeklyRestBank: dsrBank,
  weeklyRestCompensation: dsrComp,
  description,
});

/** linhas da revisão (passo 3) */
export function wizardSummary(
  mode: string | null,
  pct: Record<string, string>,
  dsrBank: string,
  dsrComp: string,
) {
  const summary: Array<[string, string]> = [
    ["Modalidade", MODES.find((m) => m.id === mode)?.titulo ?? "—"],
  ];
  if (mode === "bank")
    summary.push(
      ["Segunda a sábado", "Banco de horas 1:1"],
      [
        "Domingos e feriados",
        (
          {
            overtime100: "Hora extra 100%",
            bank100: "Banco de horas 100% (1h = 2h)",
            bank: "Banco de horas 1:1",
          } as Record<string, string>
        )[dsrBank] ?? "",
      ],
    );
  if (mode === "overtime")
    summary.push(
      ["Segunda a sexta", pct.weekdays + "%"],
      ["Sábado", pct.saturday + "%"],
      ["Domingos e feriados", pct.sunday + "%"],
    );
  if (mode === "compensation")
    summary.push(
      ["Segunda a sábado", "Compensação dentro do mês"],
      [
        "Domingos e feriados",
        ({ pay100: "Pagar 100%", compensation: "Compensar 1:1" } as Record<string, string>)[
          dsrComp
        ] ?? "",
      ],
    );
  return summary;
}

/** o botão "Continuar"/"Salvar" fica travado neste passo? */
export const wizardBlocked = (
  step: number,
  mode: string | null,
  id: number | null,
  description: string,
  pct: Record<string, string>,
  saved: boolean,
) =>
  (step === 1 && (!mode || (!id && !description.trim()))) ||
  (step === 2 && mode === "overtime" && !PERCENT_FIELDS.every((c) => pctOk(pct[c.k] ?? ""))) ||
  (step === 3 && saved);

/* ================= EDITOR COMPLETO ================= */
/** eventos da aba Eventos (chaves de `events` da API, enums/ParameterEvent) */
export const SCREEN_EVENTS: Array<[string, string, boolean?]> = [
  ["normalHours", "Horas normais", true],
  ["nightNormalHours", "Horas normais noturnas"],
  ["absences", "Horas faltas", true],
  ["mealLateness", "Horas atraso (refeição)"],
  ["lateness", "Horas atrasos", true],
  ["earlyLeave", "Saída antecipada"],
  ["nightPremium", "Adicional noturno", true],
  ["weeklyRest", "Horas D.S.R", true],
  ["weeklyRestDeducted", "Horas D.S.R descontado", true],
  ["compensationComplement", "Complemento de compensação"],
  ["compensationCredit", "Crédito de compensação"],
  ["compensationDebit", "Débito de compensação"],
  ["absenceComplement", "Complemento de falta"],
  ["creditHours", "Horas credoras"],
  ["nightCreditHours", "Horas credoras (noturno)"],
  ["debitHours", "Horas devedoras"],
  ["vacation", "Férias"],
  ["leave", "Afastamento"],
  ["noticePeriod", "Aviso prévio"],
  ["maternity", "Maternidade"],
  ["rest11h", "Intervalo 11 horas"],
  ["inItinere", "Horas in itinere"],
  ["standby", "Horas sobreaviso"],
  ["weeklyRestReflex", "Reflexo DSR"],
  ["rest35h", "Intervalo 35 horas"],
];
export const OVERTIME_WEEK = [
  "Domingo",
  "Segunda",
  "Terça",
  "Quarta",
  "Quinta",
  "Sexta",
  "Sábado",
  "Feriado",
  "Folga",
  "Descanso",
  "Compensado",
];
export const OVERTIME_ORDER = [1, 2, 3, 4, 5, 6, 0, 7, 8, 9, 10];
/** evento referenciado (EventRefDTO; na entrada basta o `eventId`) */
export type Ev = { eventId: number; code?: number | null; description?: string | null } | null;
/** faixa de hora extra (OvertimeBandDTO) */
export type OvertimeBand = { eventId: number; until: string; code?: number | null } | null;
/** dia da tabela de hora extra (OvertimeDayDTO) */
export interface OvertimeDay {
  weekday: number;
  name?: string;
  overtime: OvertimeBand[];
  standby: Ev;
  meal: Ev;
  art71: Ev;
}
/** tabela de hora extra (OvertimeTableDTO) */
export interface OvertimeTable {
  id: number | null;
  code: number | string | null;
  description: string;
  type: "D" | "N";
  distinguishesRest: boolean;
  distinguishesCompensated: boolean;
  concatenatesNight: boolean;
  distinguishesMealStandby: boolean;
  week: OvertimeDay[];
}
/** regra de crédito/débito do banco de horas (HourBankRuleDTO) */
export interface HourBankRule {
  type?: string;
  origin?: Ev;
  percentage?: string | number | null;
  destination?: Ev;
  excess?: Ev;
  showPercentage?: boolean;
}
export type MapView = Record<string, unknown>;
/** parâmetro (ParameterDTO): GET um, POST e PUT */
export interface Param {
  id?: number;
  code: number | string | null;
  description: string;
  events: Record<string, Ev>;
  calculations: MapView;
  hourBank: MapView & { credits: HourBankRule[]; debits: HourBankRule[] };
  monthly: MapView;
  dayOvertimeTable: OvertimeTable | null;
  nightOvertimeTable: OvertimeTable | null;
}
export type Tab = "eventos" | "calculos" | "bh" | "mensal" | "hed" | "hen";
export const clone = <T>(x: T): T => JSON.parse(JSON.stringify(x)) as T;

/** valor de um campo do mapa como texto ("" quando vazio) */
export const fieldText = (o: MapView, k: string) =>
  o[k] === null || o[k] === undefined ? "" : String(o[k]);

/** % de transferência do banco de horas preenchidos abaixo de 100 */
export const lowHourBankTransfers = (hourBank: MapView) =>
  (["creditPercentage", "debitPercentage"] as const).filter(
    (k) =>
      hourBank[k] !== null &&
      hourBank[k] !== undefined &&
      String(hourBank[k]).trim() !== "" &&
      Number(hourBank[k]) < 100,
  );

/** texto da confirmação quando o % de transferência está abaixo de 100 */
export const lowTransferQuestion = (
  hourBank: MapView,
  hourBankPct: ReturnType<typeof lowHourBankTransfers>,
) =>
  `O % de transferência do banco de horas está abaixo de 100 (${hourBankPct.map((k) => (k.startsWith("credit") ? "crédito " : "débito ") + String(hourBank[k]) + "%").join(", ")}).\nNo fechamento só essa parte vai para o próximo mês; o resto vai para o excedente.\nPara transferir tudo (como no legado), deixe o % vazio.\n\nSalvar assim mesmo?`;

/** a aba tem algum campo com erro? (nomes de `details.fields` da API) */
export const tabHasError = (a: Tab, campos: Iterable<string>) =>
  [...campos].some(
    (k) =>
      (a === "eventos" && k.startsWith("events.")) ||
      (a === "calculos" && (k.startsWith("calculations.") || k === "dayOvertimeTable")) ||
      (a === "bh" && k.startsWith("hourBank.")) ||
      ((a === "hed" || a === "hen") && k.startsWith("overtimeTable.")),
  );

/** tabela de HE vazia criada a partir do parâmetro */
export const newOvertimeTable = (code: number, p: Param, day: boolean): OvertimeTable => ({
  id: null,
  code,
  description: `CD_PAR: ${p.code} | ${p.description}`.slice(0, 100),
  type: day ? "D" : "N",
  distinguishesRest: false,
  distinguishesCompensated: false,
  concatenatesNight: false,
  distinguishesMealStandby: false,
  week: OVERTIME_WEEK.map((name, k) => ({
    weekday: k,
    name,
    overtime: [null, null, null, null],
    standby: null,
    meal: null,
    art71: null,
  })),
});

/** o dia pode ser editado (descanso/compensado só quando diferenciados)? */
export const overtimeDayEnabled = (t: OvertimeTable, x: number) =>
  (x !== 9 || t.distinguishesRest) && (x !== 10 || t.distinguishesCompensated);

/** muda campos de um dia da tabela */
export const changeOvertimeDay = (t: OvertimeTable, day: number, p: Partial<OvertimeDay>) => ({
  ...t,
  week: t.week.map((x, k) => (k === day ? { ...x, ...p } : x)),
});

/** cópia profunda das faixas de um dia */
export const overtimeDayConfig = (o: OvertimeDay) => ({
  overtime: clone(o.overtime),
  standby: clone(o.standby),
  meal: clone(o.meal),
  art71: clone(o.art71),
});

/** texto da confirmação de "Aplicar configuração" */
export const applyDayQuestion = (day: number, target: number[]) =>
  `Copiar a configuração de ${OVERTIME_WEEK[day]} para ${target
    .filter((x) => x !== day)
    .map((x) => OVERTIME_WEEK[x])
    .join(", ")}?`;

/** copia as faixas do dia para os dias alvo (menos ele mesmo) */
export const applyDayTo = (t: OvertimeTable, d: OvertimeDay, day: number, target: number[]) => ({
  ...t,
  week: t.week.map((x, k) =>
    target.includes(k) && k !== day ? { ...x, ...overtimeDayConfig(d) } : x,
  ),
});

/** número digitado (ou vazio) para a API: vazio = null */
const numOrNull = (v: unknown) =>
  v === null || v === undefined || String(v).trim() === "" ? null : Number(v);

/**
 * corpo do POST/PUT /api/registrations/parameters (ParameterDTO): código e números da tela em número,
 * vazio = null (inteiros e percentuais do banco de horas), tipo do desconto do adicional e da hora extra com o padrão.
 */
export function parameterBody(p: Param): Param {
  const body = clone(p);
  body.code = intOrNull(body.code);
  body.calculations.nightPremiumBreakDeductionType =
    Number(body.calculations.nightPremiumBreakDeductionType) || 1;
  body.calculations.overtimeType = body.calculations.overtimeType || "entryDay";
  const bh = body.hourBank;
  for (const k of ["creditPercentage", "debitPercentage"]) bh[k] = numOrNull(bh[k]);
  for (const k of ["tolerance", "creditValidity", "debitValidity"]) bh[k] = intOrNull(bh[k]);
  if (!bh.cycleStart) bh.cycleStart = null;
  for (const l of [bh.credits, bh.debits])
    for (const r of l ?? []) r.percentage = numOrNull(r.percentage) ?? 0;
  for (const t of [body.dayOvertimeTable, body.nightOvertimeTable])
    if (t) t.code = intOrNull(t.code);
  return body;
}
