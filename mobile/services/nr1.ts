/*
 * NR-1 (facial expression at punch time), only for companies with NR-1 ON in the panel (the server sends nr1:true in
 * the employment). Same measures and calibration as app 2.x and the server (Nr1.java). The result shows only on the
 * site (owner request, 18/10/2026): the app measures silently during the confirmation and sends it with the punch.
 * The reading uses the app names (types/nr1.ts); api/punches/nr1.ts converts it to the keys the server reads.
 */
import type { Nr1Reading, Nr1Summary } from '../types/nr1.ts';

export const NR1_CAL = {
  scale: 2,
  mouthBase: 0.25,
  mouthPressed: 0.15,
  mouthNeutral: 0.03,
  mouthCurveRange: 0.05,
  mouthSadRange: 0.045,
  eyeBase: 0.085,
  eyeClosed: 0.045,
  browBase: 0.245,
  browFrowned: 0.195,
  foreheadBase: 0.29,
  foreheadRaised: 0.34,
  browGapBase: 0.265,
  browGapFrowned: 0.215,
  sadnessWeight: 0.45,
  fatigueWeight: 0.3,
  stressWeight: 0.25,
  restWeight: 0.04,
  smileBonus: 10,
} as const;

export const clamp = (v: number, a: number, b: number): number => (v < a ? a : v > b ? b : v);
/** 0 at the bad limit, 1 at the good limit */
export const scaled = (value: number | null | undefined, bad: number, good: number): number =>
  value == null || !Number.isFinite(value) ? 0 : clamp((value - bad) / (good - bad || 1), 0, 1);

export interface Measurements {
  eyeOpening: number;
  browHeight: number;
  foreheadHeight: number;
  browGap: number;
  mouthOpening: number;
  mouthCurve: number;
  smileLift: number;
  scale: number;
}

interface P {
  x: number;
  y: number;
}

/** landmarks: 68 x,y pairs in sequence (as the face engine sends them) */
export function measurements(points: readonly number[]): Measurements | null {
  if (!points || points.length < 136) return null;
  const point = (i: number): P => ({ x: points[i * 2] ?? 0, y: points[i * 2 + 1] ?? 0 });
  const distance = (a: P, b: P) => Math.hypot(a.x - b.x, a.y - b.y);
  const centerY = (...qs: P[]) => qs.reduce((s, q) => s + q.y, 0) / qs.length;
  const mouthLeft = point(48);
  const mouthRight = point(54);
  const top = point(51);
  const low = point(57);
  const eyeWidth = distance(point(36), point(45)) || 1; // scale reference (stable)
  const eyeOpening =
    (Math.abs(point(37).y - point(41).y) + Math.abs(point(43).y - point(47).y)) / 2;
  const mouthWidth = distance(mouthLeft, mouthRight) || 1;
  return {
    eyeOpening: eyeOpening / eyeWidth,
    // eyelid TO eyebrow (positive = above the eye; in the image Y grows downwards)
    browHeight:
      (centerY(point(37), point(38), point(39), point(40), point(41)) -
        point(19).y +
        (centerY(point(43), point(44), point(45), point(46), point(47)) - point(24).y)) /
      2 /
      eyeWidth,
    foreheadHeight:
      (centerY(point(36), point(39)) -
        point(19).y +
        (centerY(point(42), point(45)) - point(24).y)) /
      2 /
      eyeWidth,
    browGap: distance(point(21), point(22)) / eyeWidth,
    mouthOpening: Math.abs(top.y - low.y) / mouthWidth,
    mouthCurve: ((mouthLeft.y + mouthRight.y) / 2 - (top.y + low.y) / 2) / eyeWidth,
    // mouth corner above the inner upper lip line (62): positive = smile, negative = drooping corner
    smileLift: (point(62).y - (mouthLeft.y + mouthRight.y) / 2) / mouthWidth,
    scale: NR1_CAL.scale,
  };
}

export interface Score {
  serenity: number;
  sadness: number;
  tension: number;
  fatigue: number;
  stress: number;
  smile: number;
}

export function score(measures: Measurements | null): Score | null {
  if (!measures) return null;
  const C = NR1_CAL;
  const smile = scaled(measures.smileLift, C.mouthNeutral, C.mouthNeutral + C.mouthCurveRange);
  const sad = scaled(-measures.smileLift, C.mouthNeutral, C.mouthNeutral + C.mouthSadRange);
  const lips = 1 - scaled(measures.mouthOpening, C.mouthPressed, C.mouthBase);
  const lowBrow = 1 - scaled(measures.browHeight, C.browFrowned, C.browBase);
  const wrinkle = scaled(measures.browGap, C.browGapBase, C.browGapFrowned);
  const tense = clamp(0.45 * lips + 0.3 * lowBrow + 0.25 * wrinkle, 0, 1);
  const eyelid = 1 - scaled(measures.eyeOpening, C.eyeClosed, C.eyeBase);
  const fatigue = clamp(0.65 * eyelid + 0.35 * lowBrow, 0, 1);
  const forehead = scaled(measures.foreheadHeight, C.foreheadBase, C.foreheadRaised);
  const stress = clamp(0.55 * forehead + 0.45 * wrinkle, 0, 1);
  const obs = clamp(
    C.sadnessWeight * sad +
      C.fatigueWeight * fatigue +
      C.stressWeight * stress +
      C.restWeight * (1 - smile) * (1 - sad),
    0,
    1,
  );
  return {
    serenity: clamp(100 * (1 - obs) + C.smileBonus * smile * (1 - sad), 0, 100),
    sadness: sad,
    tension: tense,
    fatigue,
    stress,
    smile,
  };
}

export interface Sample extends Measurements {
  serenity: number;
  smileScore: number;
  quality: number;
}

/** sample of one frame (null = bad reading, ignored) */
export function sample(points: readonly number[], quality: number): Sample | null {
  const measures = measurements(points);
  const scores = score(measures);
  if (!measures || !scores) return null;
  return { ...measures, serenity: scores.serenity, smileScore: scores.smile, quality };
}

/** deviation and range of the scores -> 0..100 (the higher, the more alike the readings were) */
export function stability(scores: readonly number[]): number | null {
  const valid = scores.filter(Number.isFinite);
  if (valid.length < 2) return null;
  const average = valid.reduce((s, x) => s + x, 0) / valid.length;
  const deviation = Math.sqrt(valid.reduce((s, x) => s + (x - average) ** 2, 0) / valid.length);
  const amplitude = Math.max(...valid) - Math.min(...valid);
  return clamp(
    100 * (0.7 * (1 - scaled(deviation, 0, 18)) + 0.3 * (1 - scaled(amplitude, 0, 40))),
    0,
    100,
  );
}

export function summary(
  stabilityScore: number | null,
  mean: number | null,
  readings: number,
): Nr1Summary {
  if (readings < 2)
    return {
      title: 'Leitura única',
      detail: 'Ponto registrado; as próximas leituras do dia firmam o índice.',
    };
  if (stabilityScore != null && stabilityScore >= 70)
    return {
      title: 'Feição neutra e estável',
      detail: 'Rosto firme e tranquilo durante a contagem — soma para o índice NR-1.',
    };
  if (mean != null && mean < 60)
    return {
      title: 'Feição sinalizando desgaste',
      detail:
        'Aparência de cansaço/tristeza no momento do ponto; entra no monitor NR-1 do RH/SESMT.',
    };
  if (stabilityScore != null && stabilityScore < 45)
    return {
      title: 'Feição instável na contagem',
      detail: 'O rosto mudou bastante durante a contagem; a leitura vale menos no índice.',
    };
  return { title: 'Feição neutra', detail: 'Leitura registrada no momento do ponto.' };
}

/**
 * Reading sent with the punch: mean measures + stability (null = no valid reading: the punch goes without it).
 */
export function reading(samples: readonly Sample[]): Nr1Reading | null {
  if (!samples.length) return null;
  const average = (key: keyof Sample): number | null => {
    const values = samples
      .map((item) => item[key])
      .filter((value): value is number => typeof value === 'number' && Number.isFinite(value));
    return values.length ? values.reduce((sum, value) => sum + value, 0) / values.length : null;
  };
  const mouthCurve = average('mouthCurve');
  const eyeOpening = average('eyeOpening');
  const browHeight = average('browHeight');
  const foreheadHeight = average('foreheadHeight');
  // without the essential measures the server would refuse it: no empty reading is sent
  if (mouthCurve === null || eyeOpening === null || browHeight === null || foreheadHeight === null)
    return null;
  const last = samples[samples.length - 1];
  const stable = stability(samples.map((item) => item.serenity));
  const serenity = average('serenity');
  return {
    mouthCurve,
    mouthOpening: average('mouthOpening'),
    eyeOpening,
    browHeight,
    foreheadHeight,
    browGap: average('browGap'),
    smileLift: average('smileLift'),
    scale: NR1_CAL.scale,
    confidence: Math.round((last?.quality ?? 0) * 100) / 100,
    samples: samples.length,
    smileSamples: samples.filter((item) => item.smileScore > 0).length,
    stability: stable == null ? null : Math.round(stable * 10) / 10,
    serenity: serenity == null ? null : Math.round(serenity * 10) / 10,
    summary: summary(stable, serenity, samples.length),
  };
}
