/*
 * Sync with the server (same contracts as app 2.x):
 *   - faces: the whole list of the device's companies (no photo and no CPF)
 *   - punches: sent in batches of PUNCH_BATCH_SIZE; if the server refuses the BATCH, they are sent one by one so one bad
 *     punch does not hold the others. A repeated localId is recognized by the server as a duplicate.
 */
import { downloadFaces as fetchFaces, isGrantError, registerFace } from '@/api/faces';
import { uploadPunches, type PunchSyncResult } from '@/api/punches';
import { RequestError } from '@/api/request';
import type { DeviceSession } from '@/api/session';
import { UPLOAD_TIMEOUT_MS } from '@/constants/timeouts';
import {
  deleteMeta,
  saveMeta,
  savePunch,
  clearOldPunches,
  metasWithPrefix,
  pendingPunches,
  replaceFaces,
  PunchStatus,
  type Punch,
} from '@/storage/database';
import { MetaKey } from '@/storage/keys';
import { HrPhotoError, type PendingHrPhoto } from '@/types/hrPhoto';
import { HTTP_CONFLICT } from '@/constants/http';

export type { PendingHrPhoto } from '@/types/hrPhoto';

const PUNCH_BATCH_SIZE = 30;

/** sends the HR photo queue; returns how many the server accepted */
export async function sendHrPhotos(session: DeviceSession): Promise<number> {
  let accepted = 0;
  for (const { key, value: photo } of await metasWithPrefix<PendingHrPhoto>(
    MetaKey.hrPendingPhotoPrefix,
  )) {
    if (photo.error === HrPhotoError.Grant) continue;
    try {
      await registerFace(session, {
        grant: photo.grant,
        pk: photo.pk,
        imageBase64: photo.imageBase64,
        descriptors: photo.descriptors,
        force: !!photo.force,
        takenAt: photo.takenAt,
      });
      await deleteMeta(key);
      accepted++;
    } catch (error) {
      if (!(error instanceof RequestError) || error.network) break;
      await saveMeta(key, {
        ...photo,
        error: isGrantError(error.data)
          ? HrPhotoError.Grant
          : error.status === HTTP_CONFLICT
            ? HrPhotoError.Similar
            : HrPhotoError.Other,
        message: error.message,
      } satisfies PendingHrPhoto);
    }
  }
  return accepted;
}

/** replaces the faces on the device; returns how many came */
export async function downloadFaces(session: DeviceSession): Promise<number> {
  const faces = await fetchFaces(session);
  await replaceFaces(faces);
  return faces.length;
}

function apply(punch: Punch, result: PunchSyncResult): Punch {
  const next: Punch = { ...punch, attempts: punch.attempts + 1 };
  const rejection = result.rejected[punch.localId];
  const nsr = result.accepted[punch.localId];
  if (rejection) Object.assign(next, { status: PunchStatus.Error, message: rejection });
  else if (nsr != null)
    Object.assign(next, { status: PunchStatus.Ok, nsr: String(nsr), message: null });
  else if (result.duplicates.includes(punch.localId))
    Object.assign(next, { status: PunchStatus.Ok, message: null });
  const receipt = result.receipts[punch.localId];
  if (receipt) next.receipt = receipt;
  return next;
}

/** sends the pending punches; returns how many the server confirmed. No network: throws a network RequestError. */
export async function sendPending(session: DeviceSession): Promise<number> {
  const pending = await pendingPunches();
  let confirmed = 0;
  for (let i = 0; i < pending.length; i += PUNCH_BATCH_SIZE) {
    const batch = pending.slice(i, i + PUNCH_BATCH_SIZE);
    try {
      const result = await uploadPunches(session, batch, UPLOAD_TIMEOUT_MS);
      for (const punch of batch) {
        const next = apply(punch, result);
        if (next.status === PunchStatus.Ok) confirmed++;
        await savePunch(next);
      }
    } catch (error) {
      if (!(error instanceof RequestError) || error.network || error.revoked) throw error;
      for (const punch of batch) {
        try {
          const next = apply(punch, await uploadPunches(session, [punch]));
          if (next.status === PunchStatus.Ok) confirmed++;
          await savePunch(next);
        } catch (single) {
          if (!(single instanceof RequestError) || single.network || single.revoked) throw single;
          await savePunch({
            ...punch,
            attempts: punch.attempts + 1,
            status: PunchStatus.Error,
            message: single.message,
          });
        }
      }
    }
  }
  await clearOldPunches();
  return confirmed;
}
