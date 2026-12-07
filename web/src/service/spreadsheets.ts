/* Planilhas de cadastro (/api/spreadsheets/*): lista e importação (o modelo e a exportação baixam pelo download) */
import { api } from "./api";

export const spreadsheetsService = {
  list: <T>() => api<T[]>("/api/spreadsheets"),
  /** POST /api/spreadsheets/{key}/import { file, checkOnly }: checkOnly = só confere, sem gravar */
  importFile: <T>(key: string, file: string, checkOnly: boolean) =>
    api<T>(`/api/spreadsheets/${encodeURIComponent(key)}/import`, { body: { file, checkOnly } }),
};
