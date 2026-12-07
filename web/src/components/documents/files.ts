/* Abrir e baixar arquivos protegidos dos documentos assinados (GET com o cookie da sessão) */
import { protectedFile, signedFilePath } from "../../service/documents";
/** abre um arquivo protegido numa aba nova (a aba abre antes, para o navegador não bloquear) */
export async function openFile(path: string) {
  const w = window.open("", "_blank");
  try {
    const r = await protectedFile(path);
    const u = URL.createObjectURL(await r.blob());
    if (w) w.location.href = u;
    else window.open(u, "_blank");
  } catch (e) {
    w?.close();
    throw e;
  }
}
export const viewSigned = (aid: number) => openFile(signedFilePath(aid));
export async function downloadSigned(aid: number) {
  const r = await protectedFile(signedFilePath(aid));
  const a = document.createElement("a");
  a.href = URL.createObjectURL(await r.blob());
  a.download = (r.headers.get("content-type") ?? "").includes("pdf")
    ? "documento_assinado.pdf"
    : "documento_assinado.html";
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 10_000);
}

export const readDataUrl = (f: File) =>
  new Promise<string>((ok, ko) => {
    const r = new FileReader();
    r.onload = () => ok(String(r.result));
    r.onerror = () => ko(new Error("não foi possível ler o arquivo"));
    r.readAsDataURL(f);
  });
