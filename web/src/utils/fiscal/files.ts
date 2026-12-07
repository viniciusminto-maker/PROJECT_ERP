/* Tipos e regras puras das telas AEJ/AFD (testadas em files.test.ts) */

/** ReportFiltersDTO.Company (GET /api/reports/filters) */
export interface Company {
  id: number;
  code: string | number | null;
  description: string;
  start?: string | null;
  end?: string | null;
}
/** ReportFiltersDTO.Employee */
export interface FilterEmployee {
  id: number;
  name: string;
  badge: string | number | null;
  companyId: number | null;
  dismissed?: boolean;
}
/** GET /api/reports/filters (só o que a tela usa) */
export interface Filters {
  companies: Company[];
  employees: FilterEmployee[];
}
/** RepDTO (GET /api/fiscal/reps) */
export interface Rep {
  serial: string;
  type: "repp" | "legacy" | "rep1510" | "repc" | string;
  companyId?: number | null;
  name?: string | null;
  manufacturer?: string | null;
  model?: string | null;
  typeConfirmed?: boolean | null;
  punches?: number;
  records?: number | null;
  nsr?: number | null;
  first?: string | null;
  last?: string | null;
}
/** FiscalConfigDTO (GET /api/fiscal/reps `config`, GET/POST /api/fiscal/config) */
export interface FiscalConfig {
  inpi?: string | null;
  responsibleCpf?: string | null;
  location?: string | null;
}
/** RepsDTO */
export interface Reps {
  items: Rep[];
  config?: FiscalConfig | null;
}
/** CertificateDTO (GET /api/fiscal/certificate) */
export interface Certificate {
  configured: boolean;
  holder?: string | null;
  validUntil?: string | null;
  expired?: boolean | null;
}
/** FiscalFileDTO (POST /api/fiscal/aej e /api/fiscal/afd) */
export interface Result {
  fileName: string;
  content: string;
  warnings?: string[];
  records?: number;
  punches?: number | null;
  firstNsr?: number | null;
  lastNsr?: number | null;
  ignored?: number | null;
  fileBase64?: string | null;
  signature?: string | null;
  signatureFileName?: string | null;
}

/** base64 -> bytes */
export const bytes = (b64: string) => Uint8Array.from(atob(b64), (c) => c.charCodeAt(0));

/** período de apuração atual da empresa (AAAA-MM-DD) */
export const companyPeriod = (f: Filters, id: string) => {
  const e = f.companies.find((x) => String(x.id) === id);
  return { start: String(e?.start ?? "").slice(0, 10), end: String(e?.end ?? "").slice(0, 10) };
};

/** REP-P (app + navegador) da empresa escolhida */
export const reppOf = (reps: Rep[], company: string) =>
  reps.find((x) => x.type === "repp" && String(x.companyId) === company);
/** relógios físicos (REP-C / REP 1510) */
export const physicalReps = (reps: Rep[]) =>
  reps.filter((x) => x.type !== "repp" && x.type !== "legacy");

/** colaboradores da empresa que casam com a busca (nome ou crachá) */
export function filterPersons(F: Filters | null, company: string, search: string) {
  const t = search.trim().toLowerCase();
  return (F?.employees ?? []).filter(
    (p) =>
      String(p.companyId) === company &&
      (!t || p.name.toLowerCase().includes(t) || String(p.badge) === t),
  );
}

/** id da empresa escolhida (texto do select) -> número da API */
export const companyIdOf = (company: string): number | null =>
  company && Number.isInteger(Number(company)) ? Number(company) : null;
