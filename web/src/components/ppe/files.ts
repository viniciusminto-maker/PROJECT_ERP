/*
 * Arquivos do EPI: baixar arquivo/PDF, abrir o termo e ler imagem. Os estilos do EPI entram aqui (na mesma posição em
 * que entravam pelo antigo shared.tsx, o primeiro módulo do EPI que as outras telas importam).
 */
import { ppeFile } from "../../service/ppe";
import { fileNameFromDisposition } from "../../utils/ppe/files";
import "../../assets/styles/person.css";
import "../../assets/styles/closure.css";
import "../../assets/styles/ppe.css";

const fileName = (r: Response, fallbackName: string) =>
  fileNameFromDisposition(r.headers.get("Content-Disposition") ?? "", fallbackName);
export async function download(path: string, fallbackName: string, body?: unknown) {
  const r = await ppeFile(path, body);
  const a = document.createElement("a");
  a.href = URL.createObjectURL(await r.blob());
  a.download = fileName(r, fallbackName);
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 10_000);
}
/** abre um PDF protegido numa aba nova (a aba abre antes, para o navegador não bloquear) */
export async function openPdf(path: string) {
  const w = window.open("", "_blank");
  try {
    const r = await ppeFile(path);

    const u = URL.createObjectURL(await r.blob());
    if (w) w.location.href = u;
    else window.open(u, "_blank");
  } catch (e) {
    w?.close();
    throw e;
  }
}
export const openTerm = (id: number) => openPdf(`/api/ppe/movements/${id}/term`);

/** arquivo -> JPEG reduzido (máx. 1200 px) */
export function readImage(fileObj: File): Promise<string> {
  return new Promise((ok, ko) => {
    const fr = new FileReader();
    fr.onload = () => {
      const img = new Image();
      img.onload = () => {
        const k = Math.min(1, 1200 / Math.max(img.width, img.height));
        const c = document.createElement("canvas");
        c.width = img.width * k;
        c.height = img.height * k;
        c.getContext("2d")?.drawImage(img, 0, 0, c.width, c.height);
        ok(c.toDataURL("image/jpeg", 0.85));
      };
      img.onerror = () => ko(new Error("Imagem inválida."));
      img.src = String(fr.result);
    };
    fr.onerror = () => ko(new Error("Não foi possível ler o arquivo."));
    fr.readAsDataURL(fileObj);
  });
}
