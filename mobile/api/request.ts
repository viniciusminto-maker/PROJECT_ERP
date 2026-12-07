/*
 * The only HTTP entry point of the app (same role as hub-app's `projecterpReq`): base URL + path, auth headers, timeout,
 * network error, JSON parse and one error class. The api/<domain> modules build on it; screens never call it directly.
 */
import { DEVICE_REQUEST_TIMEOUT_MS } from '../constants/timeouts.ts';
import type { EmployeeCredential } from '../types/face.ts';
import { HTTP_FORBIDDEN, HTTP_NO_CONTENT, HTTP_UNAUTHORIZED } from '../constants/http.ts';

export const NO_CONNECTION_MESSAGE = 'Sem conexão com o servidor';

export const RequestErrorType = {
  /** no answer: no network, timeout, or an answer that is not from the API */
  Network: 'network',
  /** the server answered with an error status */
  Http: 'http',
} as const;
export type RequestErrorType = (typeof RequestErrorType)[keyof typeof RequestErrorType];

/** error codes of the API ({ status, message, code, errors|details }) the app decides on */
export const ApiErrorCode = {
  /** the employee credential (X-Colaborador) is missing, expired or does not cover the employee */
  EmployeeCredential: 'EMPLOYEE_CREDENTIAL',
  /** same, on the people manager grant and the employee PPE routes */
  EmployeeCredentialRequired: 'EMPLOYEE_CREDENTIAL_REQUIRED',
  /** the people manager / HR grant expired or is no longer valid */
  GrantInvalid: 'GRANT_INVALID',
  /** login: the user has an authenticator app (code missing) */
  MfaCodeRequired: 'MFA_CODE_REQUIRED',
  /** login: wrong authenticator code */
  MfaCodeInvalid: 'MFA_CODE_INVALID',
  /** material save: the CA is not in the official base (saved again with manualCa) */
  CaOutsideOfficialBase: 'CA_OUTSIDE_OFFICIAL_BASE',
} as const;
export type ApiErrorCode = (typeof ApiErrorCode)[keyof typeof ApiErrorCode];

const EMPLOYEE_CREDENTIAL_CODES: readonly string[] = [
  ApiErrorCode.EmployeeCredential,
  ApiErrorCode.EmployeeCredentialRequired,
];

/** "code" of an error body ('' when absent) */
export const errorCodeOf = (data: Record<string, unknown>): string =>
  typeof data.code === 'string' ? data.code : '';

export class RequestError extends Error {
  readonly type: RequestErrorType;
  /** HTTP status (null for network errors) */
  readonly status: number | null;
  /** parsed error body ({ status, message, code, errors|details }; {} when empty or not JSON) */
  readonly data: Record<string, unknown>;

  constructor(
    message: string,
    type: RequestErrorType,
    status: number | null = null,
    data: Record<string, unknown> = {},
  ) {
    super(message);
    this.type = type;
    this.status = status;
    this.data = data;
  }

  static network(): RequestError {
    return new RequestError(NO_CONNECTION_MESSAGE, RequestErrorType.Network);
  }

  /** API error code (EMPLOYEE_CREDENTIAL, GRANT_INVALID...; '' when absent) */
  get code(): string {
    return errorCodeOf(this.data);
  }

  get network(): boolean {
    return this.type === RequestErrorType.Network;
  }

  /** device deactivated in the panel (or panel session expired) */
  get revoked(): boolean {
    return this.status === HTTP_UNAUTHORIZED;
  }

  /** the employee credential expired or does not cover this pk: recognize the face again */
  get needsFace(): boolean {
    return this.status === HTTP_FORBIDDEN && EMPLOYEE_CREDENTIAL_CODES.includes(this.code);
  }
}

export const isNetworkError = (error: unknown): boolean =>
  error instanceof RequestError && error.network;

export const AuthKind = {
  None: 'none',
  /** paired device token ("Authorization: Device dvc_..."), plus the employee credential when it covers the pk */
  Device: 'device',
  /** panel session (login of a site user) */
  Bearer: 'bearer',
  /** warehouse without panel session: device token + the 30-day warehouse credential ("X-Almox") */
  Warehouse: 'warehouse',
} as const;
export type AuthKind = (typeof AuthKind)[keyof typeof AuthKind];

export type RequestAuth =
  | { kind: typeof AuthKind.None }
  | {
      kind: typeof AuthKind.Device;
      token: string;
      credential?: EmployeeCredential | null;
      /** employment the call is about: the credential is sent only if it covers it */
      pk?: string;
    }
  | { kind: typeof AuthKind.Bearer; token: string }
  | { kind: typeof AuthKind.Warehouse; deviceToken: string; credential: string | null };

export const ResponseType = { Json: 'json', Base64: 'base64' } as const;
export type ResponseType = (typeof ResponseType)[keyof typeof ResponseType];

export type HttpMethod = 'GET' | 'POST' | 'PUT' | 'DELETE';

export interface RequestOptions {
  base: string;
  path: string;
  method?: HttpMethod;
  /** sent as JSON */
  body?: unknown;
  /** null = no timeout */
  timeoutMs?: number | null;
  auth?: RequestAuth;
  /** an OK answer that is not JSON counts as no network (a tunnel page instead of the API) */
  nonJsonIsNetwork?: boolean;
  /** base64 = the body is binary (PDF) and comes back as base64 */
  responseType?: ResponseType;
  /** current time (tests) */
  now?: () => number;
}

export interface RawResponse {
  status: number;
  ok: boolean;
  /** parsed body ({} when empty or not JSON) */
  data: Record<string, unknown>;
}

export function authHeaders(auth: RequestAuth | undefined, now: number): Record<string, string> {
  const headers: Record<string, string> = {};
  if (!auth) return headers;
  switch (auth.kind) {
    case AuthKind.Device: {
      if (auth.token) headers.Authorization = 'Device ' + auth.token;
      const credential = auth.credential;
      if (
        credential &&
        credential.expiresAt > now &&
        (!auth.pk || credential.pks.includes(auth.pk))
      )
        headers['X-Colaborador'] = credential.token;
      break;
    }
    case AuthKind.Bearer:
      headers.Authorization = 'Bearer ' + auth.token;
      break;
    case AuthKind.Warehouse:
      headers.Authorization = 'Device ' + auth.deviceToken;
      if (auth.credential) headers['X-Almox'] = auth.credential;
      break;
  }
  return headers;
}

const BASE64_CHUNK = 0x8000;

export function bytesToBase64(bytes: Uint8Array): string {
  let binary = '';
  for (let i = 0; i < bytes.length; i += BASE64_CHUNK)
    binary += String.fromCharCode(...bytes.subarray(i, i + BASE64_CHUNK));
  return btoa(binary);
}

async function send(options: RequestOptions): Promise<Response> {
  const now = options.now ?? Date.now;
  const headers: Record<string, string> = {
    Accept: 'application/json',
    ...authHeaders(options.auth, now()),
  };
  if (options.body !== undefined) headers['Content-Type'] = 'application/json';
  const timeoutMs = options.timeoutMs === undefined ? DEVICE_REQUEST_TIMEOUT_MS : options.timeoutMs;
  const controller = timeoutMs === null ? null : new AbortController();
  const timer = controller ? setTimeout(() => controller.abort(), timeoutMs ?? 0) : null;
  try {
    return await fetch(options.base + options.path, {
      method: options.method ?? 'GET',
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      signal: controller?.signal,
    });
  } catch {
    throw RequestError.network();
  } finally {
    if (timer) clearTimeout(timer);
  }
}

async function readJson(response: Response): Promise<Record<string, unknown> | null> {
  try {
    const parsed: unknown = await response.json();
    return parsed && typeof parsed === 'object' ? (parsed as Record<string, unknown>) : {};
  } catch {
    return null;
  }
}

/** the text for the user is the API "message" (PT-BR) */
const httpError = (status: number, data: Record<string, unknown>) =>
  new RequestError(
    typeof data.message === 'string' && data.message ? data.message : 'Erro ' + status,
    RequestErrorType.Http,
    status,
    data,
  );

/** answer without throwing on an error status (login needs the status and body); throws only without network */
export async function requestRaw(options: RequestOptions): Promise<RawResponse> {
  const response = await send(options);
  const data = await readJson(response);
  // 204 (no content) is a real answer of the API, not a tunnel page
  if (
    data === null &&
    response.ok &&
    response.status !== HTTP_NO_CONTENT &&
    options.nonJsonIsNetwork
  )
    throw RequestError.network();
  return { status: response.status, ok: response.ok, data: data ?? {} };
}

/** answer body; throws RequestError (network or http) */
export async function request<T>(options: RequestOptions): Promise<T> {
  if (options.responseType === ResponseType.Base64) {
    const response = await send(options);
    if (!response.ok) throw httpError(response.status, (await readJson(response)) ?? {});
    return bytesToBase64(new Uint8Array(await response.arrayBuffer())) as T;
  }
  const answer = await requestRaw(options);
  if (!answer.ok) throw httpError(answer.status, answer.data);
  return answer.data as T;
}
