/* Tipos e regras puras da tela Solicitações do app (testadas em rules.test.ts) */

/** item das listas de GET /api/timesheet/options (OptionDTO) */
export interface Option {
  id: number | null;
  code?: number | string | null;
  description: string;
}
/** GET /api/timesheet/options (só as listas que a tela usa) */
export interface TimesheetOptions {
  punchReasons?: Option[];
  events?: Option[];
  justifications?: Option[];
}
export type RequestType = "MISSING_PUNCH" | "ALLOWANCE" | "MEDICAL_CERTIFICATE";
export type RequestStatus = "PENDING" | "APPLYING" | "APPROVED" | "REJECTED" | "CANCELLED";
/** SolicitationDTO (fila do RH: com name/badge/payrollCode/company) */
export interface AppRequest {
  id: number;
  employeeId?: number;
  type: RequestType;
  status: RequestStatus;
  day: string;
  until?: string | null;
  hours?: string[] | null;
  reason?: string | null;
  hasPhoto?: boolean;
  answer?: string | null;
  result?: string | null;
  createdAt: string;
  decidedAt?: string | null;
  decidedBy?: string | null;
  sourceEventId?: number | null;
  sourceEventDescription?: string | null;
  name?: string;
  badge?: number | null;
  payrollCode?: string | null;
  company?: string | null;
}
/** SolicitationListDTO */
export interface RequestList {
  pending: number;
  items: AppRequest[];
}

export const TYPE: Record<string, [string, string, string]> = {
  MISSING_PUNCH: ["Incluir marcação", "ti-clock-plus", "azul"],
  ALLOWANCE: ["Abonar o dia", "ti-calendar-check", "laranja"],
  MEDICAL_CERTIFICATE: ["Atestado", "ti-first-aid-kit", "vermelho"],
};
export const STATUS: Record<string, string> = {
  PENDING: "Pendente",
  APPLYING: "Aplicando",
  APPROVED: "Aprovada",
  REJECTED: "Recusada",
  CANCELLED: "Cancelada pelo colaborador",
};
/** classe CSS da situação (mesmas de antes: st-pendente, st-aprovada...) */
const STATUS_CLASS: Record<string, string> = {
  PENDING: "pendente",
  APPLYING: "aplicando",
  APPROVED: "aprovada",
  REJECTED: "recusada",
  CANCELLED: "cancelada",
};
export const statusClass = (s: string) => "st-" + (STATUS_CLASS[s] ?? s.toLowerCase());

/** dia ou período pedido (DD/MM/AAAA) */
export const requestDays = (x: AppRequest, br: (d: string) => string) =>
  x.until && x.until !== x.day ? `${br(x.day)} a ${br(x.until)}` : br(x.day);

/** horas digitadas ("08:00, 12:00") -> lista */
export const splitHours = (hours: string) => hours.split(/[\s,;]+/).filter(Boolean);

/** campos do abono que faltam escolher */
export const missingAllowanceFields = (origin: string, destination: string) =>
  [!origin && "origem", !destination && "destino"].filter(Boolean) as string[];

/** id escolhido num select (texto) -> número da API; vazio/inválido -> null */
export const idOrNull = (v: string): number | null => {
  const n = Number(v);
  return v.trim() && Number.isInteger(n) ? n : null;
};

/** corpo do POST /api/solicitations/{id}/approve da marcação esquecida */
export const missingPunchApproval = (justification: string, hours: string) => ({
  justificationId: idOrNull(justification),
  hours: splitHours(hours),
});

/** corpo do POST /api/solicitations/{id}/approve do abono/atestado */
export const allowanceApproval = (
  origin: string,
  destination: string,
  justification: string,
  wholeDay: boolean,
  allowanceHours: string,
) => ({
  sourceEventId: idOrNull(origin),
  targetEventId: idOrNull(destination),
  justificationId: idOrNull(justification),
  wholeDay,
  allowanceHours,
});
