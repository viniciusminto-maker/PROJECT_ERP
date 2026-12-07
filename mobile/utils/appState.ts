/* Pure rules of the app state (context/AppContext): who stays recognized, valid credential, when to download faces. */
import { MINUTE_MS } from '../constants/time.ts';
import { Mode } from '../types/device.ts';
import type { Employee, EmployeeCredential, Person } from '../types/face.ts';

/** the employee credential must still be valid for at least this long */
const CREDENTIAL_MIN_REMAINING_MS = MINUTE_MS;

/**
 * Who stays recognized after reading the face of `person`. Personal mode: whoever is signed in only leaves with the
 * Sair button (another face does not switch by itself). The same person keeps the chosen employment.
 */
export function nextEmployee(
  current: Employee | null,
  person: Person,
  mode: Mode | undefined,
  now: () => number,
): Employee | null {
  if (current && mode === Mode.Personal && current.person.key !== person.key) return current;
  const employment =
    current && current.person.key === person.key ? current.employment : person.employments[0];
  return employment ? { person, employment, recognizedAt: now() } : current;
}

/** does the employee credential still cover this employment for at least CREDENTIAL_MIN_REMAINING_MS? */
export const credentialCovers = (
  credential: EmployeeCredential | null,
  pk: string,
  now: number,
): boolean =>
  !!(
    credential &&
    credential.pks.includes(pk) &&
    credential.expiresAt - now > CREDENTIAL_MIN_REMAINING_MS
  );

/** download the faces again: HR photos sent, explicit request, device without faces or copy too old */
export const needsFaces = (
  hrPhotos: number,
  forceFaces: boolean,
  peopleCount: number,
  syncedAt: number,
  now: () => number,
  validityMs: number,
): boolean => hrPhotos > 0 || forceFaces || !peopleCount || now() - syncedAt > validityMs;
