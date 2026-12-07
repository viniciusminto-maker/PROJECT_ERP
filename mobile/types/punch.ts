/* A punch made on this device; it stays in the local queue until the server confirms it. */
import type { Nr1Reading } from './nr1.ts';

export const PunchStatus = { Pending: 'pending', Ok: 'ok', Error: 'error' } as const;
export type PunchStatus = (typeof PunchStatus)[keyof typeof PunchStatus];

export interface Geo {
  lat: number;
  lng: number;
  /** accuracy in meters, when the phone reports it */
  accuracy: number | null;
}

export interface Punch {
  /** device-side id; the server uses "APK:" + localId as the punch series (duplicates are recognized) */
  localId: string;
  pk: string;
  name: string;
  /** ISO date-time of the punch (server time) */
  punchedAt: string;
  status: PunchStatus;
  nsr: string | null;
  /** rejection reason from the server */
  message: string | null;
  attempts: number;
  geo: Geo | null;
  /** receipt data returned by the server */
  receipt?: Receipt | null;
  /** NR-1: face measurement taken at confirmation (only companies with NR-1 enabled) */
  face?: Nr1Reading | null;
}

/** punch receipt (Portaria 671, art. 79), issued by the server with the NSR */
export interface Receipt {
  title?: string;
  /** date and time of the punch as printed on the receipt */
  punchedAt?: string;
  nsr?: string | number;
  series?: string;
  hash?: string;
  location?: string;
  /** INPI registration of the software */
  inpi?: string;
  /** signed with ICP-Brasil */
  signed?: boolean;
  employer?: { name?: string; document?: string; cno?: string };
  worker?: { name?: string; cpf?: string };
}
