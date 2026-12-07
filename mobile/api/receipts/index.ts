/* Signed PDF (ICP-Brasil) of a punch receipt, generated on the server. */
import { deviceRequest, type DeviceSession } from '../session.ts';
import { SIGNATURE_TIMEOUT_MS } from '../../constants/timeouts.ts';
import type { Receipt } from '../../types/punch.ts';
import { receiptFromApi, type ReceiptApi } from './mapper.ts';

export { receiptFromApi, type ReceiptApi } from './mapper.ts';

const routesAPI = {
  receipt: '/api/app/receipt',
};

/** GET /api/app/receipt answer (ReceiptDTO) */
interface ReceiptPdfApi {
  data: ReceiptApi | null;
  fileName: string;
  pdfBase64: string;
}

export interface ReceiptPdf {
  /** null when the server did not send the receipt data */
  receipt: Receipt | null;
  name: string;
  base64: string;
}

export async function fetchReceiptPdf(
  session: DeviceSession,
  pk: string,
  nsr: string,
  receipt: Receipt | null,
): Promise<ReceiptPdf> {
  const params = new URLSearchParams({ employeeId: pk, nsr });
  if (receipt?.series) params.set('serial', receipt.series);
  if (receipt?.hash) params.set('hash', receipt.hash);
  const answer = await deviceRequest<ReceiptPdfApi>(
    session,
    'GET',
    routesAPI.receipt + '?' + params.toString(),
    { pk, timeoutMs: SIGNATURE_TIMEOUT_MS },
  );
  return {
    receipt: answer.data ? receiptFromApi(answer.data) : null,
    name: answer.fileName,
    base64: answer.pdfBase64,
  };
}
