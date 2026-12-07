/* Tipos das respostas de /api/documents/... (espelham os DTOs de dtos/documents) */

/** status de uma cópia: signed | pending */
export type SignatureStatus = "signed" | "pending";
/** origem do documento: manual | closure (fechamento) */
export type DocumentSource = "manual" | "closure";

/** GET /api/documents/panel */
export interface DashboardApi {
  totals: {
    documents: number;
    total: number;
    signed: number;
    pending: number;
    seen: number;
    last7Days: number;
    pendingPersons: number;
    averageSimilarity: number | null;
  };
  byPeriod: Array<{ periodStart: string; periodEnd: string; total: number; signed: number }>;
  byDocument: Array<{ id: number; title: string; total: number; signed: number }>;
  pending: Array<{
    personId: number;
    name: string;
    badge: number | null;
    pending: number;
    oldest: string | null;
  }>;
  recent: Array<{
    signatureId: number;
    documentId: number;
    title: string;
    name: string;
    signedAt: string | null;
    similarity: number | null;
  }>;
  days: Array<{ day: string; count: number }>;
}

/** item de GET /api/documents */
export interface DocItem {
  id: number;
  title: string;
  description?: string | null;
  type: string;
  source: string;
  periodStart?: string | null;
  periodEnd?: string | null;
  createdAt: string;
  createdBy?: string | null;
  total: number;
  signed: number;
  seen: number;
}

/** `document` de GET /api/documents/{id} */
export interface DocDetailDocument {
  id: number;
  title: string;
  description?: string | null;
  type: string;
  source: string;
  fileName?: string | null;
  page?: number | null;
  x?: number | null;
  y?: number | null;
  w?: number | null;
  h?: number | null;
  htmlPosition?: string | null;
  periodStart?: string | null;
  periodEnd?: string | null;
  createdAt: string;
  createdBy?: string | null;
}

/** `signatures[]` de GET /api/documents/{id} */
export interface Signature {
  signatureId: number;
  personId: number;
  name: string;
  badge: number | null;
  status: string;
  seenAt?: string | null;
  signedAt?: string | null;
  similarity?: number | null;
  device?: string | null;
  geo?: string | null;
  hasPhoto?: boolean;
}

/** GET /api/documents/{id} */
export interface DocDetail {
  document: DocDetailDocument;
  signatures: Signature[];
}

/** `items[]` de GET /api/documents/search */
export interface Match {
  signatureId: number;
  documentId: number;
  title: string;
  type: string;
  source: string;
  periodStart?: string | null;
  periodEnd?: string | null;
  publishedAt?: string | null;
  personId: number;
  name: string;
  badge: number | null;
  company?: string | null;
  department?: string | null;
  jobTitle?: string | null;
  status: string;
  seenAt?: string | null;
  signedAt?: string | null;
  similarity?: number | null;
}

/** GET /api/documents/search */
export interface SearchResult {
  items: Match[];
  more: boolean;
}

/** GET /api/documents/filters */
export interface DocFilters {
  companies: Array<{ id: number; name: string }>;
  departments: Array<{ id: number; name: string }>;
  jobTitles: Array<{ id: number; name: string }>;
}

/** POST /api/documents/convert */
export interface Converted {
  type: "pdf" | "html";
  html?: string | null;
  pdfBase64?: string | null;
}
/** posição da assinatura no POST /api/documents (page -1 = última página) */
export interface Position {
  page: number;
  x: number;
  y: number;
  w: number;
  h: number;
  html: "end" | "marker";
}
/** POST /api/documents (201) */
export interface PublishResult {
  id: number;
  recipientCount: number;
  message?: string | null;
}
/** item de GET /api/documents/persons */
export interface PersonDoc {
  personId: number;
  name: string;
  badge: number | null;
  companyId?: number | null;
  company?: string | null;
  department?: string | null;
  jobTitle?: string | null;
  hasFace?: boolean;
}
