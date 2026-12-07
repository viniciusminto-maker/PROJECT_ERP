/* Tipos do registro de ponto pelo site (/api/clocking/..., /api/app/receipt): espelham os DTOs da API */

/** EmployeeLinkDTO: vínculo ativo da mesma pessoa (duplo vínculo) */
export interface EmploymentLink {
  employeeId: number;
  name?: string;
  payrollCode?: string | null;
  badge?: number | null;
  companyId?: number | null;
  company?: string | null;
  jobTitle?: string | null;
  cnpj?: string | null;
  link?: string | null;
}
/** RecognitionDTO.Candidate (links só no best) */
export interface Best {
  employeeId: number;
  name: string;
  badge?: number | null;
  distance: number;
  links?: EmploymentLink[] | null;
}
/** RecognitionDTO: resposta do POST /api/clocking/recognize */
export interface Recognition {
  matched: boolean;
  autoConfirm?: boolean | null;
  best?: Best | null;
  second?: Best | null;
  candidates?: Best[];
}
/** ReceiptDataDTO.Party */
export interface ReceiptParty {
  name: string;
  doc: string;
  cno?: string | null;
}
/** ReceiptDataDTO: itens do comprovante (art. 79) */
export interface Receipt {
  title: string;
  serial: string;
  nsr: string;
  employer: ReceiptParty;
  location?: string | null;
  worker: ReceiptParty;
  punchTime: string;
  recordedAt?: string;
  inpi?: string | null;
  hash?: string | null;
  signed?: boolean;
}
/** ReceiptDTO: GET /api/app/receipt */
export interface ReceiptFile {
  data: Receipt;
  fileName: string;
  pdfBase64: string;
}
/** Nr1ReadingDTO (só o que a tela usa) */
export interface Nr1Reading {
  id?: number;
  punchTime?: string;
  serenity: number;
  discomfort?: number;
  band: string;
  color?: string;
}
/** PunchResultDTO: resposta do POST /api/clocking/register */
export interface PunchResult {
  employee?: { employeeId: number; name: string };
  warning?: string | null;
  nr1?: Nr1Reading | null;
  receipt?: Receipt | null;
}
/** MirrorDTO.Hours */
export interface DayHours {
  workedMinutes: number;
  allowanceMinutes: number;
  totalMinutes: number;
  baseMinutes?: number | null;
  balanceMinutes: number;
}
/** MirrorDTO.DaySummary (GET /api/clocking/days; só o que a tela usa) */
export interface Day {
  date: string;
  weekdayIndex?: number;
  punchCount: number;
  hasAllowance?: boolean;
  rollover?: boolean;
  hours: DayHours;
}
export type Phase =
  | "parada"
  | "carregando"
  | "procurando"
  | "desafio1"
  | "desafio2"
  | "identificando";
