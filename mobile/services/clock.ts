/*
 * Network time: a punch uses the SERVER time, never only the phone clock (which can be wrong or changed).
 * Each time the app talks to the server it keeps the offset (server - phone), corrected by half the round trip.
 */
import { MINUTE_MS } from '../constants/time.ts';
import type { Clock } from '../types/clock.ts';

export type { Clock } from '../types/clock.ts';
export { syncClock } from '../utils/clock.ts';

/** an offset larger than this means the phone clock was changed: the punch is refused with a notice */
const MAX_CLOCK_OFFSET_MS = 2 * MINUTE_MS;

export const emptyClock = (): Clock => ({ offsetMs: null, measuredAt: null });

/** punch time: phone time + measured offset */
export function punchTime(
  clock: Clock,
  phoneNow: number = Date.now(),
): { iso: string; suspicious: boolean } {
  const offset = clock.offsetMs ?? 0;
  return {
    iso: new Date(phoneNow + offset).toISOString(),
    suspicious: Math.abs(offset) > MAX_CLOCK_OFFSET_MS,
  };
}
