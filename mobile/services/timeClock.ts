/* Time clock data with a copy on the device, used when there is no network. */
import {
  fetchHrMessages,
  fetchPendingDocumentsCount,
  markHrMessageRead,
  type HrMessage,
} from '@/api/timeClock';
import type { DeviceSession } from '@/api/session';
import { readMeta, saveMeta } from '@/storage/database';
import { MetaKey } from '@/storage/keys';
import { answerWithin } from '@/utils/async';

/** HR messages of the employee (the device copy when offline) */
export async function hrMessagesOf(
  session: DeviceSession | null,
  pk: string,
  waitMs?: number,
): Promise<HrMessage[]> {
  const key = MetaKey.hrMessages(pk);
  const fresh = session
    ? fetchHrMessages(session, pk).then(async (messages) => {
        await saveMeta(key, messages);
        return messages;
      })
    : null;
  const network = await answerWithin(fresh, waitMs);
  return network !== undefined ? network : ((await readMeta<HrMessage[]>(key)) ?? []);
}

/** marks the message as read on the server and removes it from the device copy (without waiting for either) */
export function markMessageRead(
  session: DeviceSession | null,
  message: HrMessage,
  pk: string,
): void {
  if (session) markHrMessageRead(session, message.id, pk).catch(() => {});
  const key = MetaKey.hrMessages(pk);
  readMeta<HrMessage[]>(key)
    .then((messages) =>
      saveMeta(
        key,
        (messages ?? []).filter((item) => item.id !== message.id),
      ),
    )
    .catch(() => {});
}

/** documents waiting for the employee's signature (the device copy when offline) */
export async function pendingDocumentsOf(
  session: DeviceSession | null,
  pk: string,
  waitMs?: number,
): Promise<number> {
  const key = MetaKey.pendingDocuments(pk);
  const fresh = session
    ? fetchPendingDocumentsCount(session, pk).then(async (count) => {
        await saveMeta(key, count);
        return count;
      })
    : null;
  const network = await answerWithin(fresh, waitMs);
  return network !== undefined ? network : Number(await readMeta<number>(key)) || 0;
}
