/*
 * Punch registration rules (outside the provider): who can punch now, the punch time from the network clock, the
 * local id and the stored punch. The provider only passes its state in and triggers enrichment and sync after it.
 */
import * as Crypto from 'expo-crypto';
import { punchTime } from '@/services/clock';
import { punchLocation } from '@/services/location';
import { savePunch, PunchStatus, type Punch } from '@/storage/database';
import type { Clock } from '@/types/clock';
import type { Employee } from '@/types/face';
import type { Nr1Reading } from '@/types/nr1';
import { buildPunch } from '@/utils/punch';

/** default time a recognition stays valid for punching */
export const DEFAULT_PUNCH_WINDOW_MS = 15_000;

export async function registerPunch(
  employee: Employee | null,
  clock: Clock,
  face: Nr1Reading | null,
  windowMs: number = DEFAULT_PUNCH_WINDOW_MS,
): Promise<Punch> {
  if (!employee) throw new Error('Ninguém reconhecido');
  if (Date.now() - employee.recognizedAt > windowMs)
    throw new Error('Reconheça o rosto de novo para registrar');
  const time = punchTime(clock);
  if (time.suspicious)
    throw new Error(
      'A hora do celular está diferente da hora do servidor. Ative a data e hora automáticas.',
    );
  const punch = buildPunch({
    employee,
    punchedAt: time.iso,
    geo: await punchLocation(),
    face,
    now: Date.now(),
    randomHex: Crypto.randomUUID().replace(/-/g, ''),
    pendingStatus: PunchStatus.Pending,
  });
  await savePunch(punch);
  return punch;
}
