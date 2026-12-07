/*
 * NR-1 · feição no momento do ponto (mesmas medidas do app, do painel atual e de Nr1.java, régua 2).
 * A tela já lê os 68 pontos do rosto para reconhecer a pessoa; aproveitando a mesma leitura, manda só números junto
 * com o ponto (nenhuma foto nova). Puro: testado em feicao.test.ts.
 */
export interface Pt {
  x: number;
  y: number;
}
/** vai como `face` no POST /api/clocking/register: os nomes são os do contrato (Nr1.java), não traduzir */
export interface FaceExpression {
  bocaCurvaRel: number;
  bocaAbertRel: number;
  olhoRel: number;
  sobraRel: number;
  sobRel: number;
  rugaRel: number;
  sorriso: number;
  regua: number;
  confianca: number;
  fonte: "WEB";
  serenidade?: number;
  quadro?: { titulo: string; detalhe: string };
}

export const CAL = {
  regua: 2,
  bocaNeutra: 0.03,
  bocaCurva: 0.05,
  bocaTriste: 0.045,
  olhoBase: 0.085,
  olhoFechado: 0.045,
  sobraBase: 0.245,
  sobraFranzida: 0.195,
  sobBase: 0.29,
  sobTesta: 0.34,
  rugaBase: 0.265,
  rugaFranzida: 0.215,
  pesoObs: 0.45,
  pesoFadiga: 0.3,
  pesoEstresse: 0.25,
  repouso: 0.04,
  sorrisoBonus: 10,
};
const lim = (v: number, a: number, b: number) => (v < a ? a : v > b ? b : v);
const esc = (v: number | null | undefined, bad: number, good: number) =>
  v === null || v === undefined || !Number.isFinite(v)
    ? 0
    : lim((v - bad) / (good - bad || 1), 0, 1);

/** nota local (mesma régua do servidor), só para dizer na hora se o rosto estava feliz/neutro/em desgaste */
export function score(
  m: Pick<FaceExpression, "sorriso" | "sobraRel" | "rugaRel" | "olhoRel" | "sobRel">,
) {
  const smile = esc(m.sorriso, CAL.bocaNeutra, CAL.bocaNeutra + CAL.bocaCurva);
  const sad = esc(-m.sorriso, CAL.bocaNeutra, CAL.bocaNeutra + CAL.bocaTriste);
  const lowSurplus = 1 - esc(m.sobraRel, CAL.sobraFranzida, CAL.sobraBase);
  const wrinkle = esc(m.rugaRel, CAL.rugaBase, CAL.rugaFranzida);
  const eyelid = 1 - esc(m.olhoRel, CAL.olhoFechado, CAL.olhoBase);
  const fatigue = lim(0.65 * eyelid + 0.35 * lowSurplus, 0, 1);
  const stress = lim(0.55 * esc(m.sobRel, CAL.sobBase, CAL.sobTesta) + 0.45 * wrinkle, 0, 1);
  const obs = lim(
    CAL.pesoObs * sad +
      CAL.pesoFadiga * fatigue +
      CAL.pesoEstresse * stress +
      CAL.repouso * (1 - smile) * (1 - sad),
    0,
    1,
  );
  return {
    serenity: lim(100 * (1 - obs) + CAL.sorrisoBonus * smile * (1 - sad), 0, 100),
    smileScore: smile,
  };
}

/** medidas da feição a partir dos 68 pontos e da largura da caixa do rosto; null se a leitura não serve */
export function measure(
  pts: Pt[] | undefined,
  boxWidth: number | undefined,
  confidence = 0,
): FaceExpression | null {
  if (!pts || pts.length < 68 || !boxWidth) return null;
  const p = (i: number) => pts[i] as Pt;
  const d = (a: Pt, b: Pt) => Math.hypot(a.x - b.x, a.y - b.y);
  const cy = (...qs: Pt[]) => qs.reduce((s, q) => s + q.y, 0) / qs.length;
  const mouthLeft = p(48),
    mouthRight = p(54),
    topEdge = p(51),
    bottom = p(57);
  const mouthWidth = d(mouthLeft, mouthRight) || 1;
  const eyeWidth = d(p(36), p(45)) || 1; // tudo em relação à largura dos olhos (no Y da imagem, "acima" é menor)
  const m: FaceExpression = {
    bocaCurvaRel: ((mouthLeft.y + mouthRight.y) / 2 - (topEdge.y + bottom.y) / 2) / eyeWidth,
    bocaAbertRel: Math.abs(topEdge.y - bottom.y) / mouthWidth,
    olhoRel: (Math.abs(p(37).y - p(41).y) + Math.abs(p(43).y - p(47).y)) / 2 / eyeWidth,
    sobraRel:
      (cy(p(37), p(38), p(39), p(40), p(41)) -
        p(19).y +
        (cy(p(43), p(44), p(45), p(46), p(47)) - p(24).y)) /
      2 /
      eyeWidth,
    sobRel: (cy(p(36), p(39)) - p(19).y + (cy(p(42), p(45)) - p(24).y)) / 2 / eyeWidth,
    rugaRel: d(p(21), p(22)) / eyeWidth,
    sorriso: (p(62).y - (mouthLeft.y + mouthRight.y) / 2) / mouthWidth, // canto da boca acima do lábio superior interno: sorriso
    regua: CAL.regua,
    confianca: confidence,
    fonte: "WEB",
  };
  const n = score(m);
  m.serenidade = Math.round(n.serenity * 10) / 10;
  m.quadro =
    n.smileScore >= 0.6
      ? {
          titulo: "Feição feliz",
          detalhe:
            "Sorriso no momento do ponto: soma para o índice NR-1, como a feição neutra estável.",
        }
      : {
          titulo: "Leitura única",
          detalhe: "Ponto registrado; as próximas leituras das últimas 24 h firmam o índice.",
        };
  return m;
}
