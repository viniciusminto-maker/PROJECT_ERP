/* Rotas do NR-1 (/api/nr1/*) */
import { api, qs } from "./api";
import type {
  Nr1Companies,
  Nr1Data,
  Nr1History,
  Nr1Term,
  Signature,
  TenantKey,
} from "../model/nr1";

export const nr1Service = {
  /** GET /api/nr1/data com from, to, window e os filtros preenchidos */
  data: (query: Record<string, string>) => api<Nr1Data>("/api/nr1/data" + qs(query)),
  person: (personId: number, from: string, to: string, window: "24h" | "day") =>
    api<Nr1History>("/api/nr1/person" + qs({ personId, from, to, window })),
  companies: () => api<Nr1Companies>("/api/nr1/companies"),
  keys: () => api<TenantKey[]>("/api/nr1/keys"),
  /** liga/desliga uma empresa da base (company = id ou "all") */
  setKey: (tenantId: string, company: string, active: boolean, signature: Signature) =>
    api<{ companies?: number; message?: string }>(
      `/api/nr1/keys/${encodeURIComponent(tenantId)}/${company}`,
      { method: "PUT", body: { active, ...signature } },
    ),
  term: () => api<Nr1Term>("/api/nr1/term"),
};
