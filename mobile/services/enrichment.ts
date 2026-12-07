/*
 * Enrichment (2.x): a punch with a very safe reading (75%+) keeps that face sample in the person's registration (on
 * the device right away and on the server), which keeps the original plus the most recent ones. It does not learn
 * when the reading is far from the registered samples or looks like another person (rules in utils/enrichment.ts).
 */
import { sendFaceSample } from '@/api/faces';
import type { DeviceSession } from '@/api/session';
import type { Person } from '@/services/recognition';
import { readFace, saveFace } from '@/storage/database';
import { canEnrich, withLearnedSample, withSample, type LastMatch } from '@/utils/enrichment';

/** returns the person with the sample learned (null = the reading is not used) */
export async function enrichFace(
  person: Person,
  pk: string,
  match: LastMatch | null,
  people: readonly Person[],
  session: DeviceSession | null,
): Promise<Person | null> {
  if (!canEnrich(match, person, people)) return null;
  for (const employment of person.employments) {
    const face = await readFace(employment.pk).catch(() => null);
    if (!face || !face.descriptors.length) continue;
    await saveFace({
      ...face,
      descriptors: withSample(face.descriptors, face.baseCount || 1, match.descriptor),
    }).catch(() => {});
    break;
  }
  if (session) sendFaceSample(session, pk, match.descriptor).catch(() => {});
  return withLearnedSample(person, match.descriptor);
}
