import { bytes, type Result } from "../../utils/fiscal/files";

function downloadFile(name: string, data: BlobPart, type: string) {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([data], { type: type }));
  a.download = name;
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 3000);
}
/** AFD: os bytes exatos da API (ISO-8859-1); AEJ: texto em UTF-8; depois a assinatura .p7s ao lado */
export function downloadResult(j: Result) {
  if (j.fileBase64) downloadFile(j.fileName, bytes(j.fileBase64), "text/plain;charset=iso-8859-1");
  else downloadFile(j.fileName, j.content, "text/plain;charset=utf-8");
  const sig = j.signature;
  if (sig)
    setTimeout(
      () =>
        downloadFile(
          j.signatureFileName ?? j.fileName + ".p7s",
          bytes(sig),
          "application/pkcs7-signature",
        ),
      400,
    );
}
