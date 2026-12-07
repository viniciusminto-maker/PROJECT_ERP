/* Pure parts of the punch registration (tested with `node --test`). */
import type { Employee } from '../types/face.ts';
import type { Geo, Punch, PunchStatus } from '../types/punch.ts';
import type { Nr1Reading } from '../types/nr1.ts';

/** random characters at the end of the local id */
const LOCAL_ID_RANDOM_CHARS = 6;

/** local id with the same format and length as app 2.x ("mob_<ms>_<6>"): the server uses "APK:" + localId as series */
export const punchLocalId = (now: number, randomHex: string) =>
  'rn_' + now + '_' + randomHex.slice(0, LOCAL_ID_RANDOM_CHARS);

export function buildPunch(input: {
  employee: Employee;
  punchedAt: string;
  geo: Geo | null;
  /** NR-1 expression measured during the confirmation (kept only for employments with NR-1 on) */
  face: Nr1Reading | null;
  now: number;
  randomHex: string;
  pendingStatus: PunchStatus;
}): Punch {
  const { employee } = input;
  return {
    localId: punchLocalId(input.now, input.randomHex),
    pk: employee.employment.pk,
    name: employee.person.name,
    punchedAt: input.punchedAt,
    status: input.pendingStatus,
    nsr: null,
    message: null,
    attempts: 0,
    geo: input.geo,
    face: employee.employment.nr1 ? input.face : null,
  };
}
