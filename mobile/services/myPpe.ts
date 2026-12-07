/* "My PPE" with a copy on the device for when there is no network (the term PDF too, once opened online). */
import { fetchMyPpe, fetchPpeTerm, type MyPpe, type PpeTerm } from '@/api/ppe';
import type { DeviceSession } from '@/api/session';
import { deleteMeta, readMeta, saveMeta } from '@/storage/database';
import { MetaKey, type CachedValue } from '@/storage/keys';
import {
  LegacyPpeKey,
  myPpeCacheFromLegacy,
  ppeTermFromLegacy,
  readWithLegacy,
  type MetaStore,
} from '@/storage/legacyPpe';

const metaStore: MetaStore = { read: readMeta, save: saveMeta, remove: deleteMeta };

export async function loadMyPpe(session: DeviceSession, pk: string): Promise<MyPpe> {
  const mine = await fetchMyPpe(session, pk);
  await saveMeta(MetaKey.ppeMine(pk), {
    value: mine,
    savedAt: Date.now(),
  } satisfies CachedValue<MyPpe>);
  return mine;
}

export const cachedMyPpe = (pk: string): Promise<CachedValue<MyPpe> | null> =>
  readWithLegacy(metaStore, MetaKey.ppeMine(pk), LegacyPpeKey.mine(pk), myPpeCacheFromLegacy);

export async function loadPpeTerm(
  session: DeviceSession,
  pk: string,
  id: number,
): Promise<PpeTerm> {
  const term = await fetchPpeTerm(session, pk, id);
  await saveMeta(MetaKey.ppeTerm(id), term);
  return term;
}

export const cachedPpeTerm = (id: number): Promise<PpeTerm | null> =>
  readWithLegacy(metaStore, MetaKey.ppeTerm(id), LegacyPpeKey.term(id), ppeTermFromLegacy);
