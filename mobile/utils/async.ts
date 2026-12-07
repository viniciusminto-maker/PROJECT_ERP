/* Small async helpers with no device dependency (tested with node --test). */

/**
 * the server answer if it comes within waitMs (no waitMs: waits the whole request); undefined when there is no
 * request, it failed or it is late. A late answer keeps going and still saves the device copy for the next time.
 */
export async function answerWithin<T>(
  request: Promise<T> | null,
  waitMs?: number,
): Promise<T | undefined> {
  if (!request) return undefined;
  const settled = request.catch(() => undefined);
  if (waitMs === undefined) return settled;
  let timer: ReturnType<typeof setTimeout> | undefined;
  const late = new Promise<undefined>((resolve) => {
    timer = setTimeout(() => resolve(undefined), waitMs);
  });
  try {
    return await Promise.race([settled, late]);
  } finally {
    clearTimeout(timer);
  }
}
