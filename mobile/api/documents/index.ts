/*
 * Documents to sign (panel › Documentos): list, one document (PDF or HTML) and the signature
 * (docs/contrato/documents.md, "App").
 */
import { deviceRequest, query, type DeviceSession } from '../session.ts';
import { SIGNATURE_TIMEOUT_MS } from '../../constants/timeouts.ts';
import type { Geo } from '../../types/punch.ts';
import type { SignatureMark } from '../../types/pdf.ts';
import { optional } from '../../utils/object.ts';

const routesAPI = {
  list: '/api/app/documents',
  document: (id: number) => `/api/app/documents/${id}`,
  sign: (id: number) => `/api/app/documents/${id}/sign`,
};

export const DocumentStatus = { Signed: 'signed' } as const;
export type DocumentStatus = (typeof DocumentStatus)[keyof typeof DocumentStatus];

export const DocumentFormat = { Pdf: 'pdf', Html: 'html' } as const;
export type DocumentFormat = (typeof DocumentFormat)[keyof typeof DocumentFormat];

export type { SignatureMark } from '../../types/pdf.ts';

/** AppPositionDTO: box on the PDF, or "html" (marker | end) on an HTML document */
interface SignaturePositionApi {
  page?: number | null;
  x?: number | null;
  y?: number | null;
  w?: number | null;
  h?: number | null;
  html?: string | null;
}

const signatureMarkFromApi = (
  position: SignaturePositionApi | null | undefined,
): SignatureMark | null =>
  position
    ? {
        page: Number(position.page) || 0,
        x: Number(position.x) || 0,
        y: Number(position.y) || 0,
        w: Number(position.w) || 0,
        h: Number(position.h) || 0,
      }
    : null;

export interface DocumentItem {
  id: number;
  title: string;
  description?: string;
  /** DocumentStatus (unknown codes pass through: not signed yet) */
  status: string;
  /** period the document refers to (YYYY-MM-DD) */
  start?: string;
  end?: string;
  publishedAt?: string;
  signedAt?: string;
}

export interface Document extends DocumentItem {
  format: string;
  pdfBase64?: string;
  html?: string;
  signaturePosition?: SignatureMark | null;
}

/** an item of GET /api/app/documents (AppDocumentItemDTO); dates without time zone (local) */
export interface DocumentItemApi {
  signatureId: number;
  title: string;
  description?: string | null;
  /** signed | pending */
  status: string;
  type?: string;
  source?: string;
  periodStart?: string | null;
  periodEnd?: string | null;
  publishedAt?: string | null;
  signedAt?: string | null;
}

/** GET /api/app/documents/{signatureId} (AppDocumentDTO) */
export interface DocumentApi {
  signatureId: number;
  title: string;
  status: string;
  signedAt?: string | null;
  type: string;
  pdfBase64?: string | null;
  html?: string | null;
  position?: SignaturePositionApi | null;
}

const STATUS_FROM_API: Record<string, DocumentStatus> = { signed: DocumentStatus.Signed };

/** null from the API = absent field (as before) */
export const documentItemFromApi = (item: DocumentItemApi): DocumentItem => ({
  id: item.signatureId,
  title: item.title,
  description: optional(item.description),
  status: STATUS_FROM_API[item.status] ?? item.status,
  start: optional(item.periodStart),
  end: optional(item.periodEnd),
  publishedAt: optional(item.publishedAt),
  signedAt: optional(item.signedAt),
});

export const documentFromApi = (document: DocumentApi): Document => ({
  id: document.signatureId,
  title: document.title,
  status: STATUS_FROM_API[document.status] ?? document.status,
  signedAt: optional(document.signedAt),
  format: document.type,
  pdfBase64: optional(document.pdfBase64),
  html: optional(document.html),
  signaturePosition: signatureMarkFromApi(document.position),
});

/** DocumentSignature -> SignRequestDTO */
export const signatureToApi = (pk: string, signed: DocumentSignature) => ({
  personId: Number(pk),
  signature: signed.signature,
  photo: signed.photo,
  descriptor: signed.descriptor,
  geo: signed.geo
    ? { lat: signed.geo.lat, lng: signed.geo.lng, accuracy: signed.geo.accuracy }
    : null,
  device: signed.deviceLabel,
});

export async function fetchDocuments(session: DeviceSession, pk: string): Promise<DocumentItem[]> {
  const answer = await deviceRequest<{ items?: DocumentItemApi[]; pendingCount?: number }>(
    session,
    'GET',
    routesAPI.list + query({ personId: pk }),
    { pk },
  );
  return (answer.items ?? []).map(documentItemFromApi);
}

export async function fetchDocument(
  session: DeviceSession,
  pk: string,
  id: number,
): Promise<Document> {
  return documentFromApi(
    await deviceRequest<DocumentApi>(
      session,
      'GET',
      routesAPI.document(id) + query({ personId: pk }),
      {
        pk,
        timeoutMs: SIGNATURE_TIMEOUT_MS,
      },
    ),
  );
}

export interface DocumentSignature {
  /** signature PNG as a data URL */
  signature: string;
  /** photo taken right now; the server compares it with the registered face */
  photo: string;
  descriptor: number[] | null;
  geo: Geo | null;
  /** app and device description kept with the signature */
  deviceLabel: string;
}

/** returns the server message, if any */
export async function signDocument(
  session: DeviceSession,
  pk: string,
  id: number,
  signed: DocumentSignature,
): Promise<string | undefined> {
  const answer = await deviceRequest<{ similarity?: number; message?: string }>(
    session,
    'POST',
    routesAPI.sign(id),
    { body: signatureToApi(pk, signed), pk, timeoutMs: SIGNATURE_TIMEOUT_MS },
  );
  return answer.message;
}
