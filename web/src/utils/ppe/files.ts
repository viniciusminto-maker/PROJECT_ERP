/* Regras puras dos arquivos do EPI (testadas em files.test.ts) */

/** nome do arquivo do cabeçalho Content-Disposition (ou o nome padrão) */
export const fileNameFromDisposition = (header: string, fallbackName: string) =>
  /filename="([^"]+)"/.exec(header)?.[1] ?? fallbackName;

/** caixa do traço da assinatura (lê de 2 em 2 pixels o canal alfa da imagem RGBA) */
export function inkBounds(px: ArrayLike<number>, w: number, h: number) {
  let x0 = w,
    y0 = h,
    x1 = 0,
    y1 = 0;
  for (let y = 0; y < h; y += 2)
    for (let x = 0; x < w; x += 2)
      if ((px[(y * w + x) * 4 + 3] ?? 0) > 20) {
        x0 = Math.min(x0, x);
        x1 = Math.max(x1, x);
        y0 = Math.min(y0, y);
        y1 = Math.max(y1, y);
      }
  return { x0, y0, x1, y1 };
}

/** quem assina o termo, pelo título do movimento */
export const signerLabel = (title: string) =>
  /descarte/i.test(title)
    ? "O responsável pelo descarte"
    : /transporte/i.test(title)
      ? "O transportador"
      : "O colaborador";

/** parâmetros preenchidos -> query string (os vazios ficam de fora) */
export const filledQuery = (params: Record<string, string>) =>
  new URLSearchParams(Object.entries(params).filter(([, v]) => v)).toString();
