/* Log de alterações e log do sistema (/api/log, /api/log/system) */
import { api } from "./api";

export const logsService = {
  /** GET /api/log; `query` = query string já montada (com o "?") */
  changes: <T>(query: string) => api<T>("/api/log" + query),
  /** GET /api/log/system; `query` = query string já montada (com o "?") */
  system: <T>(query: string) => api<T>("/api/log/system" + query),
};
