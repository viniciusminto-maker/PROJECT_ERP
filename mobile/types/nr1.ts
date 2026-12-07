/*
 * NR-1 reading taken during the punch confirmation (services/nr1.ts measures it). App names in English; the keys the
 * server reads are produced only by api/punches/nr1.ts (nr1ToApi).
 */

/** short text about the reading (shown on the site) */
export interface Nr1Summary {
  title: string;
  detail: string;
}

export interface Nr1Reading {
  /** mean measures of the samples, relative to the eye distance / mouth width (see services/nr1.ts) */
  mouthCurve: number;
  mouthOpening: number | null;
  eyeOpening: number;
  browHeight: number;
  foreheadHeight: number;
  browGap: number | null;
  smileLift: number | null;
  /** calibration scale (NR1_CAL.scale) */
  scale: number;
  /** quality of the last sample (0..1, 2 decimals) */
  confidence: number;
  /** samples taken */
  samples: number;
  /** samples with some smile */
  smileSamples: number;
  /** 0..100 (null with fewer than 2 samples) */
  stability: number | null;
  /** mean serenity 0..100 */
  serenity: number | null;
  /** always set by services/nr1.ts; absent only in an old stored reading that had no summary */
  summary?: Nr1Summary;
}
