/* Pure rules of the face registration by the people manager (PE-13). */
import type { Descriptor, Person } from '../types/face.ts';
import type { HrPerson, ManagerGrant } from '../types/hr.ts';

export type { HrPerson } from '../types/hr.ts';

/** photo filter of the list */
export const PhotoFilter = {
  All: 'all',
  WithPhoto: 'withPhoto',
  WithoutPhoto: 'withoutPhoto',
} as const;
export type PhotoFilter = (typeof PhotoFilter)[keyof typeof PhotoFilter];

/** people manager grant: online = just came from the server (direct list and saving); offline = the one kept here */
export interface ManagerSession {
  manager: string;
  grant: string;
  online: boolean;
}

/** people manager grant kept on the device for offline use */
export type StoredGrant = ManagerGrant;

/** the list shows at most this many rows */
const MAX_ROWS = 300;

/** list filtered by the search (name or badge) and by the photo filter */
export function filterPeople(
  all: readonly HrPerson[],
  search: string,
  filter: PhotoFilter,
  hasPhoto: (person: HrPerson) => boolean,
): HrPerson[] {
  const term = search.trim().toLowerCase();
  return all
    .filter(
      (person) =>
        (!term ||
          person.name.toLowerCase().includes(term) ||
          String(person.badge) === search.trim()) &&
        (filter === PhotoFilter.All || (filter === PhotoFilter.WithPhoto) === hasPhoto(person)),
    )
    .slice(0, MAX_ROWS);
}

/**
 * the person on this device (other than the given pk) whose face is closest to the new samples;
 * `score(sample, personDescriptors)` is the recognition score (lower = closer)
 */
export function closestOther(
  people: readonly Person[],
  pk: string,
  samples: readonly Descriptor[],
  score: (sample: Descriptor, descriptors: Descriptor[]) => number,
): { person: Person; distance: number } | undefined {
  return people
    .filter((person) => !person.employments.some((employment) => employment.pk === pk))
    .map((person) => ({
      person,
      distance: Math.min(...samples.map((sample) => score(sample, person.descriptors))),
    }))
    .sort((a, b) => a.distance - b.distance)[0];
}
