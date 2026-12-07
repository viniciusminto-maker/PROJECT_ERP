/* Documentos para assinatura (/api/documents/*): as telas chamam estas funções em vez de montar URL e método */
import { api } from "./api";

export const documentsPanel = <T>() => api<T>("/api/documents/panel");
export const listDocuments = <T>() => api<T>("/api/documents");
export const getDocument = <T>(id: number | string) => api<T>("/api/documents/" + id);
/** arquiva (DELETE) */
export const archiveDocument = (id: number | string) =>
  api("/api/documents/" + id, { method: "DELETE" });
/** exclui de vez (confirma pelo título) */
export const deleteDocument = (id: number | string, title: string) =>
  api(`/api/documents/${id}/delete`, { body: { title } });
export const publishDocument = <T>(body: unknown) => api<T>("/api/documents", { body });
export const convertDocument = <T>(fileName: string, base64: string) =>
  api<T>("/api/documents/convert", { body: { fileName, base64 } });
export const documentPersons = <T>() => api<T>("/api/documents/persons");
export const documentFilters = <T>() => api<T>("/api/documents/filters");
/** `query` já montada (sem o "?") */
export const searchDocuments = <T>(query: string) => api<T>("/api/documents/search?" + query);
/** arquivo protegido (GET com o cookie da sessão), como Response crua */
export const protectedFile = (path: string) => api<Response>(path, { raw: true });
export const signaturePhoto = (signatureId: number | string) =>
  protectedFile(`/api/documents/signatures/${signatureId}/photo`);
export const signedFilePath = (signatureId: number | string) =>
  `/api/documents/signatures/${signatureId}/file`;
