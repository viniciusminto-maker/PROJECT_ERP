/* Configuração dos relatórios (títulos, endereços, tipos de ocorrência, atalhos de eventos) e filtros puros (testados em reportConfig.test.ts) */
import type { ReportFiltersDTO } from "../../model/reports.ts";

/** tipo do relatório = rota na API (POST /api/reports/<tipo>) */
export type ReportType = "timeCard" | "closure" | "occurrences" | "hourBank" | "totals";
export const REPORTS: Record<ReportType, { title: string; sub: string; landscape: boolean }> = {
  timeCard: {
    title: "Espelho de ponto",
    sub: "Batidas, eventos do dia, totais e resumo (eventos que geram resumo) por colaborador",
    landscape: true,
  },
  closure: {
    title: "Fechamento",
    sub: "Eventos do período de apuração por colaborador (eventos que geram resumo)",
    landscape: false,
  },
  occurrences: {
    title: "Ocorrências",
    sub: "Faltas, falta de marcação (F.M.), atrasos, horas extras, dias sem jornada e divergência de horário",
    landscape: true,
  },
  hourBank: {
    title: "Banco de horas",
    sub: "Saldo anterior, créditos, débitos e saldo atual no período",
    landscape: false,
  },
  totals: {
    title: "Totalizador acumulado",
    sub: "Soma dos eventos escolhidos por colaborador em qualquer período (vários meses), com subtotais por departamento e empresa",
    landscape: true,
  },
};
/** endereço de cada relatório na tela (/#/reports/<x>; não muda com o contrato da API) */
export const REPORT_PATH: Record<ReportType, string> = {
  timeCard: "time-card",
  closure: "closure",
  occurrences: "occurrences",
  hourBank: "hour-bank",
  totals: "totals",
};

/** valores dos filtros da tela (useReport), com os nomes do corpo da API; os <select> guardam o id como texto */
export interface ReportValues {
  companyId: string;
  departmentId: string;
  jobTitleId: string;
  start: string;
  end: string;
  referenceDate: string;
  includeDismissed: boolean;
  minimumLateness: string;
  minimumOvertime: string;
  showZeros: boolean;
  /** só na tela: subtotais por departamento no totalizador */
  subtotals: boolean;
  summaryOnly: boolean;
  payrollOnly: boolean;
}

const idOrNull = (v: string): number | null => (v && Number(v) ? Number(v) : null);

/** corpo de POST /api/reports/* no contrato novo (os campos que um relatório não usa são ignorados pela API) */
export function reportBody(
  type: ReportType,
  v: ReportValues,
  employeeIds: number[],
  eventIds: number[],
  types: Record<string, boolean>,
): Record<string, unknown> {
  const body: Record<string, unknown> = {
    companyId: idOrNull(v.companyId),
    departmentId: idOrNull(v.departmentId),
    jobTitleId: idOrNull(v.jobTitleId),
    employeeIds,
    includeDismissed: v.includeDismissed,
  };
  if (type === "closure") {
    body.referenceDate = v.referenceDate || null;
    body.summaryOnly = v.summaryOnly;
    body.payrollOnly = v.payrollOnly;
  } else {
    body.start = v.start || null;
    body.end = v.end || null;
  }
  if (type === "occurrences") {
    body.types = types;
    body.minimumOvertime = Number(v.minimumOvertime) || 0;
    body.minimumLateness = Number(v.minimumLateness) || 0;
  }
  if (type === "totals") {
    body.eventIds = eventIds;
    body.showZeros = v.showZeros;
  }
  return body;
}

/** item de um filtro (empresa, departamento, cargo, evento) */
export interface Item {
  id: number;
  code: string | number | null;
  description: string;
}
export type Filters = ReportFiltersDTO;
export type ReportPerson = ReportFiltersDTO["employees"][number];
/** tipos de ocorrência: chave = campo de `types` no corpo de POST /api/reports/occurrences, rótulo, padrão */
export const OCCURRENCE_TYPES: Array<[string, string, boolean]> = [
  ["absence", "Faltas", true],
  ["missingPunch", "Falta de marcação (F.M.)", true],
  ["lateness", "Atrasos", true],
  ["overtime", "Horas extras", true],
  ["noWorkday", "Batida em dia sem jornada", true],
  ["scheduleDivergence", "Divergência de horário", true],
  ["dayOff", "Folga", false],
  ["rest", "Descanso", false],
  ["holiday", "Feriado", false],
  ["vacation", "Férias", false],
  ["onLeave", "Afastado", false],
  ["dismissed", "Desligado", false],
];
export const EVENT_SHORTCUTS: Array<[string, RegExp | null]> = [
  ["Horas extras", /HORA EXTRA|NOTURN/i],
  ["Faltas e atrasos", /FALTA|ATRASO|SA[IÍ]DA/i],
  ["Banco de horas", /BANCO|CR[EÉ]DITO HORAS|D[EÉ]BITO HORAS/i],
  ["Limpar", null],
];

/** período de apuração da empresa escolhida (ou da primeira) como AAAA-MM-DD */
export const periodOf = (f: Filters, company: string) => {
  const e = f.companies.find((x) => String(x.id) === company) ?? f.companies[0];
  return { start: String(e?.start ?? "").slice(0, 10), end: String(e?.end ?? "").slice(0, 10) };
};

/** colaboradores que passam nos filtros (empresa, departamento, cargo, desligados) e na busca por nome ou crachá */
export function filterPeople(
  people: ReportPerson[],
  v: Pick<ReportValues, "companyId" | "departmentId" | "jobTitleId" | "includeDismissed">,
  search?: string,
): ReportPerson[] {
  const e = Number(v.companyId),
    d = Number(v.departmentId),
    c = Number(v.jobTitleId);
  const t = search?.trim().toLowerCase();
  return people.filter(
    (p) =>
      (!e || p.companyId === e) &&
      (!d || p.departmentId === d) &&
      (!c || p.jobTitleId === c) &&
      (v.includeDismissed || !p.dismissed) &&
      (!t || p.name.toLowerCase().includes(t) || String(p.badge ?? "") === t),
  );
}
