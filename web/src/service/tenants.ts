/* Rotas da administração de bases (/api/admin/tenants e /api/admin/import) */
import { api, qs } from "./api";
import type {
  Activation,
  Base,
  Cancellation,
  Count,
  ImportDefaults,
  ImportResult,
  Job,
  TenantCompany,
  TenantUserCreated,
} from "../model/tenants";

/** banco do Saturno disponível para importar (GET /api/admin/import/sources) */
export interface ImportSource {
  name: string;
  tableCount: number;
  employeeCount: number;
}
type Message = { message?: string };
const tenantPath = (id: string) => "/api/admin/tenants/" + encodeURIComponent(id);

export const tenantsService = {
  importSources: (server?: string) =>
    api<ImportSource[]>("/api/admin/import/sources" + qs({ server: server || undefined })),
  list: () => api<{ items: Base[]; templateTenant?: string | null }>("/api/admin/tenants"),
  count: () => api<{ items: Count[]; totalActiveEmployees: number }>("/api/admin/tenants/count"),
  cancellations: () => api<Cancellation[]>("/api/admin/tenants/cancellations"),
  activations: () => api<Activation[]>("/api/admin/tenants/activations"),
  /** cria a base; devolve o id do job que acompanha a criação */
  create: (body: Record<string, unknown>) => api<{ id: string }>("/api/admin/tenants", { body }),
  job: (id: string) => api<Job>("/api/admin/tenants/jobs/" + encodeURIComponent(id)),
  cancel: (id: string, body: { date: string; reason: string; acknowledged: boolean }) =>
    api<Message>(`${tenantPath(id)}/cancel`, { body }),
  activate: (id: string, body: Record<string, unknown>) =>
    api<Message>(`${tenantPath(id)}/activate`, { body }),
  companies: (id: string) => api<TenantCompany[]>(`${tenantPath(id)}/companies`),
  /** cria um usuário (não master) numa base, pelo POST /api/users */
  createUser: (body: {
    login: string;
    tenant: string;
    master: boolean;
    companyIds: number[];
    password?: string;
  }) => api<TenantUserCreated>("/api/users", { body }),
  importDefaults: (base: string) =>
    api<ImportDefaults>("/api/admin/import/" + encodeURIComponent(base) + "/defaults"),
  importRegistration: (body: {
    origin: string;
    server: string;
    tenant: string;
    parameterCode: number | null;
    scheduleCode: number | null;
    simulate: boolean;
  }) => api<ImportResult>("/api/admin/import/registration", { body }),
};
