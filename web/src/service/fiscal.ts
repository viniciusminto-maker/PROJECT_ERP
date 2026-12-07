/* Arquivos fiscais (/api/fiscal/*): REP-P, certificado e geração do AFD/AEJ */
import { api } from "./api";
import type { Certificate, FiscalConfig, Reps, Result } from "../utils/fiscal/files";

export const fiscalService = {
  reps: () => api<Reps>("/api/fiscal/reps"),
  certificate: () => api<Certificate>("/api/fiscal/certificate"),
  /** POST /api/fiscal/afd ou /api/fiscal/aej (url) com o corpo montado pela tela */
  generate: (url: string, body: Record<string, unknown>) => api<Result>(url, { body }),
  saveConfig: (body: { inpi: string; responsibleCpf: string; location: string }) =>
    api<FiscalConfig>("/api/fiscal/config", { body }),
};
