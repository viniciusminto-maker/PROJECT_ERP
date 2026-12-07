/* Difference between the server clock and the phone clock (punches always use server time). */
export interface Clock {
  /** server - phone, in ms (null = never talked to the server) */
  offsetMs: number | null;
  /** when the offset was measured (phone time, ms) */
  measuredAt: number | null;
}
