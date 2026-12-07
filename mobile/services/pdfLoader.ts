/*
 * Loading a PDF for the PDF window: the "device disconnected" error, the copy kept on the device for offline use and
 * the offline message live here, so screens only decide which PDF to open.
 */
import { isNetworkError } from '../api/request.ts';
import type { DeviceSession } from '../api/session.ts';

export const DEVICE_DISCONNECTED = 'Aparelho desconectado';

export interface PdfFile {
  base64: string;
  name: string;
  sub?: string;
}

export interface PdfLoadOptions {
  /** copy kept on the device, used when the server cannot be reached */
  cached?: () => Promise<PdfFile | null>;
  /** message when there is no network and no copy */
  offlineMessage?: string;
}

export async function loadPdf(
  session: DeviceSession | null,
  build: (session: DeviceSession) => Promise<PdfFile>,
  options: PdfLoadOptions = {},
): Promise<PdfFile> {
  if (!session) throw new Error(DEVICE_DISCONNECTED);
  if (!options.cached && !options.offlineMessage) return build(session);
  try {
    return await build(session);
  } catch (error) {
    const copy = options.cached ? await options.cached() : null;
    if (copy) return copy;
    if (options.offlineMessage && isNetworkError(error)) throw new Error(options.offlineMessage);
    throw error instanceof Error ? error : new Error(String(error));
  }
}
