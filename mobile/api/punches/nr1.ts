/*
 * NR-1 reading <-> the "face" object of POST /api/sync/punches. Its keys are the app protocol the server reads
 * (Nr1ReadingService.measuresOf, Nr1.java), not contract fields in English: this is the only place that knows them.
 */
import type { Nr1Reading } from '../../types/nr1.ts';

/** "face" of SyncPunchesDTO.AppPunch, exactly as the server reads it */
export interface Nr1Api {
  bocaCurvaRel: number;
  bocaAbertRel: number | null;
  olhoRel: number;
  sobraRel: number;
  sobRel: number;
  rugaRel: number | null;
  sorriso: number | null;
  regua: number;
  confianca: number;
  amostras: number;
  sorrisoAmostras: number;
  estabilidade: number | null;
  serenidade: number | null;
  quadro?: { titulo: string; detalhe: string };
}

export const nr1ToApi = (reading: Nr1Reading): Nr1Api => ({
  bocaCurvaRel: reading.mouthCurve,
  bocaAbertRel: reading.mouthOpening,
  olhoRel: reading.eyeOpening,
  sobraRel: reading.browHeight,
  sobRel: reading.foreheadHeight,
  rugaRel: reading.browGap,
  sorriso: reading.smileLift,
  regua: reading.scale,
  confianca: reading.confidence,
  amostras: reading.samples,
  sorrisoAmostras: reading.smileSamples,
  estabilidade: reading.stability,
  serenidade: reading.serenity,
  quadro: reading.summary && { titulo: reading.summary.title, detalhe: reading.summary.detail },
});

export const nr1FromApi = (face: Nr1Api): Nr1Reading => ({
  mouthCurve: face.bocaCurvaRel,
  mouthOpening: face.bocaAbertRel,
  eyeOpening: face.olhoRel,
  browHeight: face.sobraRel,
  foreheadHeight: face.sobRel,
  browGap: face.rugaRel,
  smileLift: face.sorriso,
  scale: face.regua,
  confidence: face.confianca,
  samples: face.amostras,
  smileSamples: face.sorrisoAmostras,
  stability: face.estabilidade,
  serenity: face.serenidade,
  summary: face.quadro && { title: face.quadro.titulo, detail: face.quadro.detalhe },
});

/**
 * NR-1 reading of a punch kept in the local database: punches saved before this version hold the object with the
 * server keys (olhoRel, quadro...), newer ones the app reading. Anything else = no reading. A key missing in the old
 * object stays missing (undefined is left out of the JSON), so the server gets what it would have got before.
 */
export function storedNr1(value: unknown): Nr1Reading | null {
  if (!value || typeof value !== 'object' || Array.isArray(value)) return null;
  if ('eyeOpening' in value) return value as Nr1Reading;
  if ('olhoRel' in value) return nr1FromApi(value as Nr1Api);
  return null;
}
