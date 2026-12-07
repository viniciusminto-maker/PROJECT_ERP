/* Regras puras do Tratamento coletivo (testadas em collective.test.ts) */

/**
 * linha de POST /api/timesheet/collective/pending; type = missing_punch | absence | late | early_leave
 */
export interface PendingItem {
  employeeId: number;
  name: string;
  badge: string | number;
  department?: string | null;
  companyId?: number | null;
  date: string;
  type: string;
  activity?: number | null;
  eventId?: number | null;
  minutes?: number | null;
  detail?: string | null;
}
/** GET /api/reports/filters (o que o coletivo usa) */
export interface Filters {
  companies: Array<{
    id: number;
    code: string | number;
    description: string;
    start?: string | null;
    end?: string | null;
  }>;
  departments: Array<{ id: number; code: string | number; description: string }>;
  jobTitles: Array<{ id: number; code: string | number; description: string }>;
}

/** filtros da tela (valores dos campos, em texto) */
export interface CollectiveFilter {
  companyId: string;
  departmentId: string;
  roleId: string;
  start: string;
  end: string;
  minimumLateMinutes: string;
}

/** chave única de uma linha (colaborador, data, tipo e evento) */
export const key = (i: PendingItem) => `${i.employeeId}|${i.date}|${i.type}|${i.eventId ?? ""}`;

/** agrupa por colaborador, mantendo a ordem de chegada */
export const groupBy = <T extends { employeeId: number }>(l: T[]) => {
  const m = new Map<number, T[]>();
  for (const i of l) {
    const g = m.get(i.employeeId);
    if (g) g.push(i);
    else m.set(i.employeeId, [i]);
  }
  return m;
};

/** quantas linhas de cada tipo */
export const countByType = (l: PendingItem[]) => {
  const c: Record<string, number> = {};
  for (const i of l) c[i.type] = (c[i.type] ?? 0) + 1;
  return c;
};

/** período aberto da empresa escolhida (ou da primeira) */
export const companyPeriod = (fl: Filters, company: string) => {
  const e = fl.companies.find((x) => String(x.id) === company) ?? fl.companies[0];
  return { start: String(e?.start ?? "").slice(0, 10), end: String(e?.end ?? "").slice(0, 10) };
};

/** datas de cada evento de origem (abono: uma chamada por evento) */
export const datesByEvent = (list: PendingItem[]) => {
  const byEvent = new Map<number, string[]>();
  for (const i of list) {
    const e = Number(i.eventId);
    byEvent.set(e, [...(byEvent.get(e) ?? []), i.date]);
  }
  return byEvent;
};

/** corpo de POST /api/timesheet/collective/pending (tipos marcados na tela pela chave do tipo da linha) */
export function pendingBody(f: CollectiveFilter, types: Record<string, boolean>) {
  const n = (x: string) => (x === "" ? null : Number(x));
  return {
    start: f.start || null,
    end: f.end || null,
    companyId: n(f.companyId),
    departmentId: n(f.departmentId),
    roleId: n(f.roleId),
    minimumLateMinutes: n(f.minimumLateMinutes),
    types: {
      missingPunch: !!types.missing_punch,
      absence: !!types.absence,
      late: !!types.late,
      earlyLeave: !!types.early_leave,
    },
  };
}
