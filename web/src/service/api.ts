/*
 * Cliente da API Java (mesma origem). Sessão do painel por cookie HttpOnly (o JavaScript não lê o token):
 *   - login/refresh com "X-Client: panel" -> a API entrega os cookies projecterp_s / projecterp_r / projecterp_csrf;
 *   - toda escrita leva "X-CSRF" (cookie legível projecterp_csrf), senão a API recusa (403);
 *   - 401 numa chamada: renova a sessão uma vez (/api/auth/refresh) e repete; falhou = volta para o login.
 * Erro no contrato novo: { status, message, code, errors | details }. As rotas que ainda não migraram (planilhas,
 * Maya, log) respondem { ok:false, error }, lido como reserva. As decisões olham `code`/`status`, nunca o texto.
 */

export class ApiError extends Error {
  readonly status: number;
  /** código do erro (INVALID_FIELDS, BUSINESS_RULE, NOT_FOUND, MFA_CODE_REQUIRED...); "" quando não veio */
  readonly code: string;
  /** corpo inteiro da resposta de erro (status, message, code, errors/details) */
  readonly data: Record<string, unknown>;
  constructor(message: string, status: number, data: Record<string, unknown> = {}) {
    super(message);
    this.status = status;
    this.data = data;
    this.code = typeof data.code === "string" ? data.code : "";
  }
  /** `details` do erro (dados extras da regra de negócio), ou {} */
  get details(): Record<string, unknown> {
    const d = this.data.details;
    return d && typeof d === "object" && !Array.isArray(d) ? (d as Record<string, unknown>) : {};
  }
  /** `errors` do 400 INVALID_FIELDS ({ campo: mensagem }), ou {} */
  get errors(): Record<string, string> {
    const d = this.data.errors;
    return d && typeof d === "object" && !Array.isArray(d) ? (d as Record<string, string>) : {};
  }
}

/** mensagem do corpo de erro: `message` (contrato novo) ou `error` (rotas legadas) */
export function errorMessage(j: Record<string, unknown>, fallback: string): string {
  if (typeof j.message === "string" && j.message) return j.message;
  if (typeof j.error === "string" && j.error) return j.error;
  return fallback;
}

type Listener = () => void;
const expireListeners = new Set<Listener>();
/** chamado quando a sessão acabou de vez (a tela volta para o login) */
export function onSessionExpired(f: Listener): () => void {
  expireListeners.add(f);
  return () => expireListeners.delete(f);
}

/** cabeçalho que identifica o painel (a API entrega/renova a sessão em cookie) */
export const CLIENT_HEADER = { "X-Client": "panel" } as const;

const csrf = (): string =>
  decodeURIComponent((document.cookie.match(/(?:^|;\s*)projecterp_csrf=([^;]+)/) ?? [])[1] ?? "");

let refreshing: Promise<boolean> | null = null;
function refresh(): Promise<boolean> {
  refreshing ??= fetch("/api/auth/refresh", {
    method: "POST",
    credentials: "same-origin",
    headers: { "Content-Type": "application/json", ...CLIENT_HEADER },
    body: "{}",
  })
    .then((r) => r.ok)
    .catch(() => false)
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

export interface RequestOptions {
  method?: "GET" | "POST" | "PUT" | "DELETE" | "PATCH";
  body?: unknown;
  /** devolve o Response cru (arquivos/imagens) em vez de JSON */
  raw?: boolean;
}

async function rawFetch(path: string, o: RequestOptions): Promise<Response> {
  const method = o.method ?? (o.body === undefined ? "GET" : "POST");
  const headers: Record<string, string> = { Accept: "application/json", ...CLIENT_HEADER };
  if (o.body !== undefined) headers["Content-Type"] = "application/json";
  if (method !== "GET") headers["X-CSRF"] = csrf();
  return fetch(path, {
    method: method,
    credentials: "same-origin",
    headers,
    body: o.body === undefined ? undefined : JSON.stringify(o.body),
  });
}

/** 502, 503 e 504: o proxy/gateway não alcançou o servidor */
export const GATEWAY_ERRORS: readonly number[] = [502, 503, 504];

export async function api<T = Record<string, unknown>>(
  path: string,
  o: RequestOptions = {},
): Promise<T> {
  let r: Response;
  try {
    r = await rawFetch(path, o);
    if (r.status === 401 && !path.startsWith("/api/auth/login")) {
      if (await refresh()) r = await rawFetch(path, o); // o X-CSRF muda junto com a sessão renovada
      if (r.status === 401) expireListeners.forEach((f) => f());
    }
  } catch {
    throw new ApiError("Sem conexão com o servidor", 0);
  }
  if (o.raw) {
    if (!r.ok) {
      const j = (await r.json().catch(() => ({}))) as Record<string, unknown>;
      throw new ApiError(errorMessage(j, "Erro " + r.status), r.status, j);
    }
    return r as unknown as T;
  }
  // 204 (remoções, logout) e corpo vazio viram {}
  const j = (await r.json().catch(() => ({}))) as Record<string, unknown>;
  if (!r.ok) {
    const defaultMessage = GATEWAY_ERRORS.includes(r.status)
      ? "Servidor indisponível no momento. Tente de novo em instantes."
      : "Erro " + r.status;
    throw new ApiError(errorMessage(j, defaultMessage), r.status, j);
  }
  return j as T;
}

/** URL local (blob) de uma imagem/arquivo protegido, para <img> ou download */
export async function blobUrl(path: string): Promise<string> {
  const r = await api<Response>(path, { raw: true });
  return URL.createObjectURL(await r.blob());
}

export const qs = (o: Record<string, string | number | boolean | null | undefined>): string => {
  const p = new URLSearchParams();
  for (const [k, v] of Object.entries(o))
    if (v !== undefined && v !== null && v !== "") p.set(k, String(v));
  const s = p.toString();
  return s ? "?" + s : "";
};
