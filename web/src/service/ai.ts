/* Maya, a assistente (/api/ai/*): situação, conversa em pedaços (ndjson) e as ações que ela propõe */
import { api } from "./api";

export interface AiStatus {
  ready?: boolean;
  disabled?: boolean;
  warning?: string;
}
/** corpo do POST /api/ai/chat */
export interface AiChatBody {
  screen: string;
  origin: string;
  messages: Array<{ role: string; content: string }>;
}

export const aiService = {
  status: () => api<AiStatus>("/api/ai/status"),
  /** POST /api/ai/chat: devolve o Response cru (a resposta chega aos pedaços) */
  chat: (body: AiChatBody) => api<Response>("/api/ai/chat", { raw: true, body }),
  /** executa a ação que a Maya propôs e o usuário confirmou (rota/método/corpo vêm na própria ação) */
  runAction: (route: string, method: "POST" | "PUT" | "DELETE", body: unknown) =>
    api<{ message?: string } | null>(route, { method, body }),
};
