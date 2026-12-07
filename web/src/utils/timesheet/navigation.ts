/* dados que o tratamento de ponto recebe de fora: o pedido de abertura (state da rota) e o horário do sobreaviso guardado */

/** abrir o tratamento num colaborador (e, opcional, num período) */
export interface NavigationRequest {
  pk?: number;
  start?: string;
  end?: string;
}

const text = (v: unknown): string | undefined => (typeof v === "string" ? v : undefined);

/** lê o state da rota; aceita também o formato antigo { pk, ini, fim } */
export function navigationRequest(state: unknown): NavigationRequest | null {
  if (!state || typeof state !== "object") return null;
  const s = state as Record<string, unknown>;
  return {
    pk: typeof s.pk === "number" ? s.pk : undefined,
    start: text(s.start) ?? text(s.ini),
    end: text(s.end) ?? text(s.fim),
  };
}

/** horário do último sobreaviso lançado */
export interface OnCallHours {
  start: string;
  end: string;
}
export const DEFAULT_ON_CALL: OnCallHours = { start: "18:00", end: "07:00" };

/** lê o valor guardado; aceita também o formato antigo { inicio, fim } (quem já usava não perde o horário) */
export function onCallHours(stored: unknown): OnCallHours {
  if (!stored || typeof stored !== "object") return DEFAULT_ON_CALL;
  const s = stored as Record<string, unknown>;
  return {
    start: text(s.start) ?? text(s.inicio) ?? DEFAULT_ON_CALL.start,
    end: text(s.end) ?? text(s.fim) ?? DEFAULT_ON_CALL.end,
  };
}
