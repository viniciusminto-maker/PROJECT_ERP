/* Pure step of the countdown used by hooks/useCountdown. */

/** one tick: seconds left (never below 0), fraction left (0..1) and whether it ended */
export function countdownStep(
  remaining: number,
  total: number,
): { remaining: number; fraction: number; done: boolean } {
  const next = Math.max(0, remaining - 1);
  return { remaining: next, fraction: total > 0 ? next / total : 0, done: next <= 0 };
}
