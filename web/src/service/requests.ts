/* Solicitações do app (/api/solicitations/*): as telas chamam estas funções */
import { api, qs } from "./api";

type Message = { message?: string };

export const listRequests = <T>(status: string, search: string) =>
  api<T>("/api/solicitations" + qs({ status, search }));
export const approveRequest = (id: number | string, body: unknown) =>
  api<Message>(`/api/solicitations/${id}/approve`, { body });
export const rejectRequest = (id: number | string, answer: string) =>
  api<Message>(`/api/solicitations/${id}/reject`, { body: { answer } });
/** número de solicitações pendentes (GET /api/solicitations/pending-count -> { pending }) */
export const pendingCount = () =>
  api<{ pending?: number }>("/api/solicitations/pending-count").then((r) => Number(r.pending) || 0);
