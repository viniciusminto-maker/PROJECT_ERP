/* EPI: chamadas de /api/ppe/* (materiais, estoque, inventário, movimentos, perfis, parâmetros e painel) */
import { api, qs } from "./api";
import type {
  InventoryResult,
  InventoryScreen,
  JobTitle,
  Manager,
  Material,
  MaterialDetail,
  MessageResult,
  MovementCompleted,
  MovementCreated,
  MovementDetail,
  MovementSummary,
  OfficialCa,
  PanelData,
  PersonData,
  Profile,
  SaveResult,
  StockData,
  SupportData,
  Worker,
} from "../model/ppe";

export const ppeService = {
  /* ---------- apoio, parâmetros e painel ---------- */
  support: () => api<SupportData>("/api/ppe/support"),
  panel: () => api<PanelData>("/api/ppe/panel"),
  saveParams: (body: Record<string, unknown>) => api<MessageResult>("/api/ppe/params", { body }),
  managers: () => api<Manager[]>("/api/ppe/managers"),
  saveWarehouse: (body: { code: string; description: string }) =>
    api<MessageResult>("/api/ppe/warehouse", { body }),

  /* ---------- materiais ---------- */
  /** materiais ativos; `all` inclui os inativos */
  materials: (all = false) => api<Material[]>("/api/ppe/materials" + (all ? "?all=true" : "")),
  material: (id: number | string) => api<MaterialDetail>("/api/ppe/materials/" + id),
  /** cria (sem id) ou altera (com id) */
  saveMaterial: (id: number | string | null | undefined, body: unknown) =>
    api<SaveResult>(id ? "/api/ppe/materials/" + id : "/api/ppe/materials", {
      method: id ? "PUT" : "POST",
      body,
    }),
  saveMaterialPhoto: (id: number | string, body: Record<string, unknown>) =>
    api<{ message?: string; source?: string }>(`/api/ppe/materials/${id}/photo`, { body }),
  /** foto do material (Response cru) */
  materialPhoto: (id: number | string) =>
    api<Response>(`/api/ppe/materials/${id}/photo`, { raw: true }),
  /** consulta do CA na base oficial */
  officialCa: (n: number | string) =>
    api<{ ca: OfficialCa; consultaCaUrl?: string }>("/api/ppe/ca/" + n),

  /* ---------- estoque e inventário ---------- */
  stock: (warehouse: string) => api<StockData>("/api/ppe/stock" + qs({ warehouse })),
  stockEntry: (body: unknown) => api<MessageResult>("/api/ppe/stock/entry", { body }),
  inventory: (warehouse: string) => api<InventoryScreen>("/api/ppe/inventory" + qs({ warehouse })),
  saveInventory: (body: unknown) => api<InventoryResult>("/api/ppe/inventory", { body }),

  /* ---------- colaboradores ---------- */
  searchEmployees: (q: string) => api<Worker[]>("/api/ppe/employees" + qs({ q })),
  employee: (id: number | string) => api<PersonData>("/api/ppe/employees/" + id),

  /* ---------- movimentos ---------- */
  /** `query` = query string já montada (sem o "?"); vazio = sem filtro */
  movements: (query: string) =>
    api<MovementSummary[]>("/api/ppe/movements" + (query ? "?" + query : "")),
  movement: (id: number | string) => api<MovementDetail>("/api/ppe/movements/" + id),
  createMovement: (body: unknown) => api<MovementCreated>("/api/ppe/movements", { body }),
  completeMovement: (id: number | string | null, body: unknown) =>
    api<MovementCompleted>(`/api/ppe/movements/${id}/complete`, { body }),
  cancelMovement: (id: number | string, body: unknown = {}) =>
    api(`/api/ppe/movements/${id}/cancel`, { body }),

  /* ---------- perfis por cargo ---------- */
  profiles: () => api<Profile[]>("/api/ppe/profiles"),
  jobTitles: () => api<JobTitle[]>("/api/ppe/jobTitles"),
  saveProfile: (body: unknown) => api<MessageResult>("/api/ppe/profiles", { body }),
};

/** arquivo protegido do EPI (PDF, planilha, termo) como Response crua; com corpo vai por POST */
export const ppeFile = (path: string, body?: unknown) =>
  api<Response>(path, { raw: true, ...(body !== undefined ? { body } : {}) });
