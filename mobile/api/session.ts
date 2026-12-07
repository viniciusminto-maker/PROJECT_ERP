/*
 * Session of the paired device: server address, device token and, on routes with data of ONE employee, the short
 * credential the server issues when the face matches (required since 05/11/2026).
 */
import { AuthKind, request, type HttpMethod } from './request.ts';
import type { Clock } from '../types/clock.ts';
import type { EmployeeCredential } from '../types/face.ts';

export interface DeviceSession {
  base: string;
  token: string;
  credential?: EmployeeCredential | null;
  /** called with the server clock every time /api/health answers */
  onClockSync?: (clock: Clock) => void;
}

export interface DeviceCallOptions {
  body?: unknown;
  timeoutMs?: number;
  /** employment the call is about (the employee credential is sent only if it covers it) */
  pk?: string;
  responseType?: 'json' | 'base64';
}

export function deviceRequest<T>(
  session: DeviceSession,
  method: HttpMethod,
  path: string,
  options: DeviceCallOptions = {},
): Promise<T> {
  return request<T>({
    base: session.base,
    path,
    method,
    body: options.body,
    timeoutMs: options.timeoutMs,
    responseType: options.responseType,
    auth: {
      kind: AuthKind.Device,
      token: session.token,
      credential: session.credential,
      pk: options.pk,
    },
  });
}

/** query string with each value encoded with encodeURIComponent (same URLs as before) */
export const query = (params: Record<string, string | number>): string =>
  '?' +
  Object.entries(params)
    .map(([name, value]) => `${name}=${encodeURIComponent(String(value))}`)
    .join('&');
