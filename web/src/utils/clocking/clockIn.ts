/* Textos e cálculos puros da tela Bater Ponto (testados em clockIn.test.ts) */
import type { Phase } from "../../model/clocking.ts";
export const NONE = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];
export const hm = (m0: number) => {
  const s = m0 < 0 ? "-" : "";
  const m = Math.abs(Math.round(m0 || 0));
  return `${s}${String(Math.floor(m / 60)).padStart(2, "0")}:${String(m % 60).padStart(2, "0")}`;
};
/** texto do status da câmera em cada fase */
export const TEXT: Record<Phase, string> = {
  parada: "Câmera parada",
  carregando: "Carregando o reconhecimento…",
  procurando: "Procurando rosto…",
  desafio1: "Desafio 1/2",
  desafio2: "Desafio 2/2",
  identificando: "Identificando…",
};

/** confiança do reconhecimento em % (0..100) a partir da distância do descritor */
export const confidence = (distance: number) =>
  Math.max(0, Math.min(100, (1 - Number(distance)) * 100));

/** pede confirmação de novo só se for outra pessoa ou se passaram mais de 8 s da última */
export const isNewRecord = (last: { pk: number; em: number } | null, pk: number, now: number) =>
  !last || now - last.em > 8000 || last.pk !== pk;

/** selo sobre a câmera em cada fase do desafio (vazio = sem selo) */
export const sealText = (phase: Phase) =>
  phase === "desafio1"
    ? "👈 Vire levemente para a ESQUERDA"
    : phase === "desafio2"
      ? "👉 Agora vire para a DIREITA"
      : phase === "identificando"
        ? "✅ Vivacidade OK"
        : "";

/** cor do selo sobre a câmera */
export const sealColorOf = (phase: Phase) =>
  phase === "desafio2"
    ? "rgba(96,165,250,.95)"
    : phase === "identificando"
      ? "rgba(16,185,129,.95)"
      : "rgba(251,191,36,.95)";
