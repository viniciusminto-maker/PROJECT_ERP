/* PDF window state shared by the screens: open(build) prepares the loader the PdfModal runs; close() clears it. */
import { useCallback, useState } from 'react';
import type { DeviceSession } from '@/api/session';
import { useApp } from '@/context/AppContext';
import { loadPdf, type PdfFile, type PdfLoadOptions } from '@/services/pdfLoader';

export function usePdfLoader() {
  const { api } = useApp();
  const [loader, setLoader] = useState<(() => Promise<PdfFile>) | null>(null);
  const open = useCallback(
    (build: (session: DeviceSession) => Promise<PdfFile>, options?: PdfLoadOptions) =>
      setLoader(() => () => loadPdf(api, build, options)),
    [api],
  );
  const close = useCallback(() => setLoader(null), []);
  return { loader, open, close };
}
