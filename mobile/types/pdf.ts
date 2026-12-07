/* A PDF the PDF window (components/PdfModal.tsx) shows: content, name and, when signed, where the signature goes. */
/** where the signature goes on the PDF: page (0 = last) and box as fractions of the page */
export interface SignatureMark {
  page: number;
  x: number;
  y: number;
  w: number;
  h: number;
}

export interface Pdf {
  base64: string;
  name: string;
  sub?: string;
  mark?: SignatureMark | null;
}
