/* Upload of the punches made on the device (POST /api/sync/punches, docs/contrato/clocking.md). */
import { deviceRequest, type DeviceSession } from '../session.ts';
import type { Punch, Receipt } from '../../types/punch.ts';
import { receiptFromApi, type ReceiptApi } from '../receipts/mapper.ts';
import { nr1ToApi } from './nr1.ts';

const routesAPI = {
  sync: '/api/sync/punches',
};

/** /api/sync/punches answer, by localId (SyncPunchesResultDTO) */
export interface SyncPunchesApi {
  accepted?: Record<string, string | number>;
  duplicates?: string[];
  rejected?: Record<string, string>;
  receipts?: Record<string, ReceiptApi | null>;
}

export interface PunchSyncResult {
  /** NSR of each accepted punch */
  accepted: Record<string, string | number>;
  /** already on the server */
  duplicates: string[];
  /** rejection reason of each refused punch */
  rejected: Record<string, string>;
  receipts: Record<string, Receipt>;
}

/**
 * punch -> item of POST /api/sync/punches (SyncPunchesDTO.AppPunch). The NR-1 reading ("face") goes with the keys
 * the server reads (nr1ToApi).
 */
export const punchToApi = (punch: Punch) => ({
  localId: punch.localId,
  employeeId: Number(punch.pk),
  punchTime: punch.punchedAt,
  geo: punch.geo
    ? { lat: punch.geo.lat, lng: punch.geo.lng, accuracy: punch.geo.accuracy }
    : punch.geo,
  face: punch.face ? nr1ToApi(punch.face) : null,
});

export const punchSyncFromApi = (answer: SyncPunchesApi): PunchSyncResult => ({
  accepted: answer.accepted ?? {},
  duplicates: answer.duplicates ?? [],
  rejected: answer.rejected ?? {},
  receipts: Object.fromEntries(
    Object.entries(answer.receipts ?? {})
      .filter((entry): entry is [string, ReceiptApi] => !!entry[1])
      .map(([localId, receipt]) => [localId, receiptFromApi(receipt)]),
  ),
});

export async function uploadPunches(
  session: DeviceSession,
  punches: Punch[],
  timeoutMs?: number,
): Promise<PunchSyncResult> {
  return punchSyncFromApi(
    await deviceRequest<SyncPunchesApi>(session, 'POST', routesAPI.sync, {
      body: { punches: punches.map(punchToApi) },
      timeoutMs,
    }),
  );
}
