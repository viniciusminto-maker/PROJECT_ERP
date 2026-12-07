/*
 * Foto do cadastro: reduz a imagem e calcula os descritores do rosto no navegador (face-api 1.7.13, a mesma versão e os
 * mesmos modelos do app e do painel atual, para o vetor sair igual ao que o aparelho compara). O face-api só é baixado
 * quando alguém escolhe uma foto (pedaço separado do build); os modelos vêm de ./modelos/ (mesma origem, CSP).
 */
type FaceApi = typeof import("@vladmandic/face-api");

let loadPromise: Promise<FaceApi> | null = null;
export function engine(): Promise<FaceApi> {
  loadPromise ??= (async () => {
    const fa = await import("@vladmandic/face-api");
    const base = new URL("./modelos/", document.baseURI).href;
    await Promise.all([
      fa.nets.tinyFaceDetector.loadFromUri(base),
      fa.nets.faceLandmark68Net.loadFromUri(base),
      fa.nets.faceRecognitionNet.loadFromUri(base),
    ]);
    return fa;
  })().catch((e: unknown) => {
    loadPromise = null; // tenta de novo na próxima foto
    throw e;
  });
  return loadPromise;
}

const loadImage = (src: string) =>
  new Promise<HTMLImageElement>((ok, failure) => {
    const img = new Image();
    img.onload = () => ok(img);
    img.onerror = () => failure(new Error("imagem inválida"));
    img.src = src;
  });

/** reduz para no máximo 800 px (a foto fica leve e o reconhecimento continua bom) */
export async function downscale(dataUrl: string): Promise<string> {
  const img = await loadImage(dataUrl);
  const k = Math.min(1, 800 / Math.max(img.width, img.height));
  const c = document.createElement("canvas");
  c.width = Math.round(img.width * k);
  c.height = Math.round(img.height * k);
  c.getContext("2d")?.drawImage(img, 0, 0, c.width, c.height);
  return c.toDataURL("image/jpeg", 0.9);
}

export const readFile = (f: File) =>
  new Promise<string>((ok, failure) => {
    const rd = new FileReader();
    rd.onload = () => ok(String(rd.result));
    rd.onerror = () => failure(new Error("não foi possível ler o arquivo"));
    rd.readAsDataURL(f);
  });

/**
 * MAIS VETORES de UMA foto: original + espelhada + 2 enquadramentos (mais perto / mais longe do rosto). Só entram
 * leituras do mesmo rosto (≤ 0,40 da original) e diferentes entre si (≥ 0,04) — igual ao painel atual.
 * null = nenhum rosto encontrado (a foto pode ser gravada, mas o reconhecimento não funciona com ela).
 */
export async function descriptors(dataUrl: string): Promise<number[][] | null> {
  const fa = await engine();
  const opt = new fa.TinyFaceDetectorOptions({ inputSize: 416, scoreThreshold: 0.5 });
  const img = await loadImage(dataUrl);
  const r0 = await fa.detectSingleFace(img, opt).withFaceLandmarks().withFaceDescriptor();
  if (!r0) return null;
  const d0 = Array.from(r0.descriptor);
  const out = [d0];
  try {
    const norm = (v: number[]) => {
      const m = Math.hypot(...v) || 1;
      return v.map((x) => x / m);
    };
    const dist = (a: number[], b: number[]) => {
      const na = norm(a);
      const nb = norm(b);
      return Math.hypot(...na.map((x, i) => x - (nb[i] ?? 0)));
    };
    const variants: HTMLCanvasElement[] = [];
    const mirrored = document.createElement("canvas");
    mirrored.width = img.width;
    mirrored.height = img.height;
    const g = mirrored.getContext("2d");
    if (g) {
      g.translate(img.width, 0);
      g.scale(-1, 1);
      g.drawImage(img, 0, 0);
      variants.push(mirrored);
    }
    const b = r0.detection.box;
    for (const k of [1.6, 2.6]) {
      const side = Math.max(b.width, b.height) * k;
      const cx = b.x + b.width / 2;
      const cy = b.y + b.height / 2;
      const cv = document.createElement("canvas");
      cv.width = cv.height = 420;
      cv.getContext("2d")?.drawImage(img, cx - side / 2, cy - side / 2, side, side, 0, 0, 420, 420);
      variants.push(cv);
    }
    for (const cv of variants) {
      const r = await fa.detectSingleFace(cv, opt).withFaceLandmarks().withFaceDescriptor();
      if (!r) continue;
      const v = Array.from(r.descriptor);
      if (dist(v, d0) <= 0.4 && out.every((o) => dist(v, o) >= 0.04)) out.push(v);
    }
  } catch {
    /* variantes são bônus: fica só com o vetor da foto original */
  }
  return out;
}

/** um descritor só (conferência rápida: entrega de EPI, busca pelo rosto); null = rosto não lido */
export async function descriptor(dataUrl: string): Promise<number[] | null> {
  const fa = await engine();
  const img = await loadImage(dataUrl);
  const r = await fa
    .detectSingleFace(img, new fa.TinyFaceDetectorOptions({ inputSize: 416, scoreThreshold: 0.5 }))
    .withFaceLandmarks()
    .withFaceDescriptor();
  return r ? Array.from(r.descriptor) : null;
}
