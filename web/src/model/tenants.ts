/* Tipos da administração de bases (contrato novo: docs/contrato/tenants.md e import.md) */
export type { ImportResult } from "../utils/tenants/format";

/** item de GET /api/admin/tenants (só o que a tela mostra: banco e schema físicos não vêm para o painel) */
export interface Base {
  id: string;
  label: string;
  fixed?: boolean;
}
/** item de GET /api/admin/tenants/count */
export interface Count {
  id: string;
  activeEmployees?: number | null;
  dismissedEmployees?: number | null;
  employeesWithFace?: number | null;
  companies?: number | null;
  users?: number;
  devices?: number;
  lastPunchAt?: string | null;
  error?: string | null;
}
/** item de GET /api/admin/tenants/cancellations (status: pending | offline | closed | restored | error | undone | activated) */
export interface Cancellation {
  id: string;
  label: string;
  date: string;
  reason: string;
  by?: string | null;
  registeredAt: string;
  status: string | null;
  result?: string | null;
  processedAt?: string | null;
}
/** item de GET /api/admin/tenants/activations (reason: reversal | payment | other) */
export interface Activation {
  id: number;
  tenant?: string;
  label: string;
  at: string;
  by?: string | null;
  reason: string;
  document: string;
  attachmentName?: string | null;
}
/** GET /api/admin/tenants/jobs/{id} (status: running | done | error) */
export interface Job {
  id?: string;
  status: string;
  stage: string;
  steps: Array<{ text: string; atMs: number }>;
  warnings?: string[];
}
/** GET /api/admin/import/{base}/defaults: parâmetros e horários da base de destino */
export interface ImportDefaults {
  parameters: Array<{ code: number; description: string }>;
  schedules: Array<{ code: number; description: string }>;
}
/** empresa de GET /api/admin/tenants/{id}/companies */
export interface TenantCompany {
  id: number;
  code?: string | number | null;
  name: string;
}
/** POST /api/users (usuário criado; password vem quando a API gerou a senha) */
export interface TenantUserCreated {
  login: string;
  password?: string | null;
}
