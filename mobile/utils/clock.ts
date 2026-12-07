/* Pure part of the network time (services/clock.ts): the offset measured on one answer of the server. */
import type { Clock } from '../types/clock.ts';

/** offset server - phone, corrected by half the round trip */
export function syncClock(serverTime: number, sentAt: number, receivedAt: number): Clock {
  const midpoint = sentAt + (receivedAt - sentAt) / 2;
  return { offsetMs: Math.round(serverTime - midpoint), measuredAt: receivedAt };
}
