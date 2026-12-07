/* Mapper of the auth answers (contract docs/contrato/auth.md: fields in English, errors with "code"). */
import { ApiErrorCode } from '../request.ts';

/** GET /api/auth/me of a paired device (MeDTO) */
export interface MeApi {
  tenant?: string;
  companyName?: string | null;
  deviceName?: string | null;
  username?: string | null;
}

export interface DeviceIdentity {
  tenant: string;
  /** company name; falls back to the tenant, empty when the server sent neither */
  companyName: string;
  /** device name in the panel (Dispositivos); falls back to the device user without the "device:" prefix */
  deviceName: string;
}

export const deviceInfoOf = (me: MeApi): DeviceIdentity => ({
  tenant: me.tenant ?? '',
  companyName: me.companyName || me.tenant || '',
  deviceName: me.deviceName || String(me.username ?? '').replace(/^device:/, ''),
});

/** POST /api/auth/login answer: the session on 200, the error body ({ status, message, code }) otherwise */
export interface LoginApi {
  token?: string;
  username?: string;
  tenant?: string;
  companyName?: string;
  message?: string;
  code?: string;
}

export interface LoginAnswer {
  status: number;
  ok: boolean;
  token?: string;
  user?: string;
  tenant?: string;
  companyName?: string;
  /** the user has an authenticator app: ask for the code */
  mfaRequired: boolean;
  error?: string;
  /** API error code of the refusal ('' when absent) */
  code: string;
}

const MFA_CODES: readonly string[] = [ApiErrorCode.MfaCodeRequired, ApiErrorCode.MfaCodeInvalid];

/** the API error code is about the authenticator code (missing or wrong) */
export const isMfaCode = (code: string): boolean => MFA_CODES.includes(code);

export const loginFromApi = (status: number, ok: boolean, answer: LoginApi): LoginAnswer => ({
  status,
  ok,
  token: answer.token,
  user: answer.username,
  tenant: answer.tenant,
  companyName: answer.companyName,
  mfaRequired: !ok && isMfaCode(answer.code ?? ''),
  error: ok ? undefined : answer.message,
  code: ok ? '' : (answer.code ?? ''),
});

export interface LoginCredentials {
  user: string;
  password: string;
  /** tenant of the device: the server picks the right base */
  tenantHint?: string;
  /** authenticator code */
  code?: string;
}

/** LoginRequestDTO */
export function loginToApi(credentials: LoginCredentials): Record<string, string> {
  const body: Record<string, string> = {
    username: credentials.user,
    password: credentials.password,
    tenantHint: credentials.tenantHint ?? '',
  };
  if (credentials.code) body.code = credentials.code;
  return body;
}

/** GET /api/health (HealthDTO): status "ok" and the server time in ms */
export interface HealthApi {
  status?: string;
  timestamp?: number;
  degraded?: boolean;
}

export const HEALTH_OK = 'ok';
