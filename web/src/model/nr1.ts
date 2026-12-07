/* Tipos do NR-1 (respostas de /api/nr1/..., contrato novo em inglês) */

/** NO_DATA, WORSENING, IMPROVING ou STABLE */
export type Nr1TrendState = "NO_DATA" | "WORSENING" | "IMPROVING" | "STABLE";
export interface Trend {
  change?: number | null;
  state?: Nr1TrendState | string | null;
  label?: string | null;
  recentAverage?: number | null;
  previousAverage?: number | null;
  window?: number | null;
}
export interface Traits {
  mouthCurve?: number | null;
  mouthOpening?: number | null;
  eyeOpening?: number | null;
  browGap?: number | null;
  browToEye?: number | null;
  foreheadWrinkle?: number | null;
}
export interface Reading {
  /** ISO UTC com milissegundos */
  takenAt?: string;
  source?: string;
  serial?: string;
  confidence?: number;
  serenity?: number | null;
  discomfort?: number | null;
  sadness?: number | null;
  tension?: number | null;
  fatigue?: number | null;
  stress?: number | null;
  smile?: number | null;
  traits?: Traits | null;
}
export interface Nr1Day {
  day: string;
  index?: number | null;
  average?: number | null;
  worst?: number | null;
  stability?: number | null;
  readings: Reading[];
  band?: string | null;
  color?: string | null;
  level?: number | null;
  advice?: string | null;
  discomfort?: number | null;
}
/** um dia da série da equipe (Nr1SeriesDayDTO) */
export interface SeriesDay {
  day: string;
  people?: number;
  average?: number | null;
  median?: number | null;
  worst?: number | null;
  best?: number | null;
  stability?: number | null;
  alert?: number;
  favorable?: number;
  readings?: number;
}
export interface Nr1Person {
  personId: number;
  name: string;
  badge?: number | null;
  companyId?: number | null;
  companyName?: string | null;
  departmentId?: number | null;
  departmentName?: string | null;
  jobTitleId?: number | null;
  jobTitleName?: string | null;
  dismissed?: boolean;
  index?: number | null;
  band?: string | null;
  color?: string | null;
  level?: number;
  advice?: string | null;
  trend?: Trend | null;
  days: Nr1Day[];
  totalReadings?: number;
  lastDay?: string | null;
  stability?: number | null;
  daysToObserve?: number;
  daysBelow80?: number;
}
export interface Nr1Band {
  from: number;
  to: number;
  label: string;
  color: string;
  level: number;
  advice?: string | null;
}
/** janela da leitura: "24h" (instantes ISO) ou "day" (dias aaaa-mm-dd) */
export interface Nr1Window {
  mode: string;
  hours?: number | null;
  from?: string | null;
  to?: string | null;
  readings?: number | null;
}
export interface Nr1Summary {
  people: number;
  readings?: number;
  index?: number | null;
  band?: string | null;
  color?: string | null;
  level?: number | null;
  advice?: string | null;
  stability?: number | null;
  inObservation: number;
  favorable?: number;
  worsening: number;
  improving: number;
  teamTrend?: number | null;
  lastDay?: string | null;
}
/** GET /api/nr1/data (Nr1MonitorDTO) */
export interface Nr1Data {
  from?: string;
  to?: string;
  window?: Nr1Window | null;
  warning?: string | null;
  parameters?: { memoryDays?: number } & Record<string, number>;
  bands: Nr1Band[];
  summary: Nr1Summary;
  series: SeriesDay[];
  items: Nr1Person[];
}
/** estado da tela (filtros e janela), com os nomes dos parâmetros de GET /api/nr1/data; vazio = sem filtro */
export interface Nr1State {
  from: string;
  to: string;
  window: "24h" | "day";
  companyId: string;
  departmentId: string;
  jobTitleId: string;
  personId: string;
}

/** GET /api/nr1/person (Nr1PersonHistoryDTO) */
export interface Nr1History {
  from?: string;
  to?: string;
  warning?: string | null;
  window?: Nr1Window | null;
  person: { personId: number; name: string; badge?: number | null };
  index?: number | null;
  band?: string | null;
  color?: string | null;
  level?: number | null;
  advice?: string | null;
  trend?: Trend | null;
  days: Nr1Day[];
  totalReadings?: number;
}

/** GET /api/nr1/companies (Nr1CompaniesDTO) */
export interface Nr1Companies {
  canChange?: boolean;
  items: Array<{
    id: number;
    name: string;
    active: boolean;
    legalBasis?: string | null;
    changedAt?: string | null;
    changedBy?: string | null;
  }>;
}

/** empresa na tela de todas as bases (Nr1KeyCompanyDTO) */
export interface CompanyKey {
  id: number;
  code?: number | null;
  name: string;
  active: boolean;
  legalBasis?: string | null;
  changedAt?: string | null;
  changedBy?: string | null;
  responsibleName?: string | null;
  responsibleCpf?: string | null;
  employees?: number;
  faces?: number;
  readings?: number;
  lastReading?: string | null;
  punchesToday?: number;
}
/** GET /api/nr1/keys (array de Nr1KeyTenantDTO) */
export interface TenantKey {
  id: string;
  ids?: string[];
  name: string;
  current?: boolean;
  error?: string | null;
  companies: CompanyKey[];
}
/** GET /api/nr1/term (Nr1TermDTO) */
export interface Nr1Term {
  version?: string;
  text?: string;
}
/** corpo da ativação (Nr1ActivationDTO, sem `active`, que a tela junta) */
export interface Signature {
  responsibleName: string;
  responsibleCpf: string;
  legalBasis: string;
  termAccepted: boolean;
}
