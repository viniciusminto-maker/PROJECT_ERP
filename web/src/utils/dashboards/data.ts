/* Consolidação dos painéis (gerencial e absenteísmo) — pura, testada em data.test.ts. Mesma regra do painel atual. */

/* ---------- respostas da API (contrato novo), usadas direto pela consolidação ---------- */

/** GET /api/reports/filters (ReportFiltersDTO); as listas vêm sempre (vazias quando não há) */
export interface DashboardFilters {
  companies: Array<{
    id: number;
    code?: number | null;
    description: string;
    start?: string | null;
    end?: string | null;
  }>;
  departments: Array<{ id: number; code?: string | null; description: string }>;
  jobTitles: Array<{ id: number; code?: number | null; description: string }>;
  employees: Array<{
    id: number;
    name: string;
    badge?: number | null;
    companyId: number;
    departmentId: number;
    jobTitleId: number;
    dismissed?: boolean;
  }>;
}

/** GET /api/dashboard/data?startDate=&endDate= (DashboardDTO); as listas vêm sempre (vazias quando não há) */
export interface DashboardData {
  startDate?: string;
  endDate?: string;
  events: Array<{
    id: number;
    description: string;
    nature?: string | null;
    factor?: number;
    medicalCertificate?: boolean;
    /** overtime, night, normal, credit, negative, leave, vacation, other */
    cssClass: string;
    absenceType?: string | null;
  }>;
  totals: Array<{
    employeeId: number;
    eventId: number;
    minutes: number;
    days: number;
    estimatedValue: number;
  }>;
  /** [date, employeeId, eventId, minutes] */
  days: Array<[string, number, number, number]>;
}

/** listas ausentes na resposta viram vazias (mesmos nomes da API) */
export const filtersWithLists = (f: Partial<DashboardFilters>): DashboardFilters => ({
  companies: f.companies ?? [],
  departments: f.departments ?? [],
  jobTitles: f.jobTitles ?? [],
  employees: f.employees ?? [],
});
export const dataWithLists = (d: Partial<DashboardData>): DashboardData => ({
  ...d,
  events: d.events ?? [],
  totals: d.totals ?? [],
  days: d.days ?? [],
});

/* ---------- modelo da tela ---------- */

export interface State {
  start: string;
  end: string;
  company: string;
  department: string;
  jobTitle: string;
  employee: string;
  group: "company" | "department" | "jobTitle" | "employee";
  includeLeave: boolean;
}
export type Sums = Record<string, number>;
export interface Consolidated {
  tot: {
    v: Sums;
    r: Sums;
    porEvento: Map<number, number>;
    porAus: Map<string, number>;
    pessoasHE: Set<number>;
    pessoasAus: Set<number>;
    diasFalta: number;
  };
  grupos: Map<number, { v: Sums; r: Sums; pessoas: Set<number> }>;
  porPessoa: Map<number, { v: Sums; aus: Sums }>;
  /** v traz as somas por classe e perd, prev e taxa (absenteísmo) */
  dias: Array<{ dia: string; v: Sums }>;
  semana: Array<{ perd: number; prev: number }>;
  ev: Map<number, DashboardData["events"][number]>;
}

export const pct = (a: number, b: number) => (b > 0 ? (a / b) * 100 : 0);
export const pctS = (v: number) =>
  v.toLocaleString("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 }) + "%";
export const hm = (m0?: number) => {
  let m = Math.round(m0 || 0);
  const s = m < 0 ? "-" : "";
  m = Math.abs(m);
  return `${s}${Math.floor(m / 60)}:${String(m % 60).padStart(2, "0")}`;
};

export function filteredPersons(F: DashboardFilters, state: State) {
  return F.employees.filter(
    (p) =>
      (!state.company || p.companyId === Number(state.company)) &&
      (!state.department || p.departmentId === Number(state.department)) &&
      (!state.jobTitle || p.jobTitleId === Number(state.jobTitle)) &&
      (!state.employee || p.id === Number(state.employee)),
  );
}

export function consolidate(D: DashboardData, F: DashboardFilters, state: State): Consolidated {
  const ev = new Map(D.events.map((e) => [e.id, e]));
  const personById = new Map(filteredPersons(F, state).map((p) => [p.id, p]));
  const group = (p: DashboardFilters["employees"][number]) =>
    state.group === "company"
      ? p.companyId
      : state.group === "department"
        ? p.departmentId
        : state.group === "jobTitle"
          ? p.jobTitleId
          : p.id;
  const tot: Consolidated["tot"] = {
    v: {},
    r: {},
    porEvento: new Map(),
    porAus: new Map(),
    pessoasHE: new Set(),
    pessoasAus: new Set(),
    diasFalta: 0,
  };
  const groups: Consolidated["grupos"] = new Map();
  const byPerson: Consolidated["porPessoa"] = new Map();
  const sum = (o: Sums, k: string, m: number) => {
    o[k] = (o[k] ?? 0) + m;
  };
  for (const t of D.totals) {
    const p = personById.get(t.employeeId);
    const e = ev.get(t.eventId);
    if (!p || !e) continue;
    const g = group(p);
    let G = groups.get(g);
    if (!G) groups.set(g, (G = { v: {}, r: {}, pessoas: new Set() }));
    let P = byPerson.get(p.id);
    if (!P) byPerson.set(p.id, (P = { v: {}, aus: {} }));
    G.pessoas.add(p.id);
    for (const o of [tot.v, G.v, P.v]) sum(o, e.cssClass, t.minutes);
    for (const o of [tot.r, G.r]) sum(o, e.cssClass, t.estimatedValue);
    tot.porEvento.set(e.id, (tot.porEvento.get(e.id) ?? 0) + t.minutes);
    if (e.cssClass === "overtime") tot.pessoasHE.add(p.id);
    if (e.cssClass === "negative" || e.cssClass === "leave") {
      const a =
        e.cssClass === "leave" ? "Afastamentos/atestados" : e.absenceType || "Outros débitos";
      tot.porAus.set(a, (tot.porAus.get(a) ?? 0) + t.minutes);
      sum(P.aus, a, t.minutes);
      tot.pessoasAus.add(p.id);
      if (/FALTA/i.test(e.description)) tot.diasFalta += t.days;
    }
  }
  const byDay = new Map<string, Sums>();
  for (const [day, employeeId, e, m] of D.days) {
    if (!personById.has(employeeId)) continue;
    const c = ev.get(e)?.cssClass;
    if (!c) continue;
    let o = byDay.get(day);
    if (!o) byDay.set(day, (o = {}));
    sum(o, c, m);
  }
  const week = Array.from({ length: 7 }, () => ({ perd: 0, prev: 0 }));
  const days: Consolidated["dias"] = [];
  for (
    let d = new Date(state.start + "T12:00");
    d <= new Date(state.end + "T12:00");
    d.setDate(d.getDate() + 1)
  ) {
    const k = d.toISOString().slice(0, 10);
    const o = byDay.get(k) ?? {};
    const loss = (o.negative ?? 0) + (state.includeLeave ? (o.leave ?? 0) : 0);
    const prev = (o.normal ?? 0) + (o.negative ?? 0) + (o.leave ?? 0);
    const s = week[d.getDay()];
    if (s) {
      s.perd += loss;
      s.prev += prev;
    }
    days.push({ dia: k, v: { ...o, perd: loss, prev, taxa: pct(loss, prev) } });
  }
  return { tot, grupos: groups, porPessoa: byPerson, dias: days, semana: week, ev };
}

/** perdido e previsto de um conjunto de somas (absenteísmo) */
export const losses = (v: Sums, leave: boolean) => ({
  perd: (v.negative ?? 0) + (leave ? (v.leave ?? 0) : 0),
  prev: (v.normal ?? 0) + (v.negative ?? 0) + (v.leave ?? 0),
});

/** primeiro e último dia de um mês relativo ao atual */
export function relativeMonth(delta: number, today = new Date()): [string, string] {
  const d = new Date(today.getFullYear(), today.getMonth() + delta, 1);
  const end = new Date(d.getFullYear(), d.getMonth() + 1, 0);
  const iso = (x: Date) =>
    `${x.getFullYear()}-${String(x.getMonth() + 1).padStart(2, "0")}-${String(x.getDate()).padStart(2, "0")}`;
  return [iso(d), iso(end)];
}
