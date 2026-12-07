/* Pure parts of the app <-> WebView bridge: script that calls a page function, and the guarded message parse. */

/** script injected into the page: calls `window[functionName](message)` when the page defined it */
export function bridgeCall(functionName: string, message: unknown): string {
  const target = `window.${functionName}`;
  return `${target} && ${target}(${JSON.stringify(message)}); true;`;
}

/** message posted by the page; null when it is not a JSON object (never throws) */
export function parseBridgeMessage<T extends object>(data: string): T | null {
  try {
    const parsed: unknown = JSON.parse(data);
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? (parsed as T) : null;
  } catch {
    return null;
  }
}
