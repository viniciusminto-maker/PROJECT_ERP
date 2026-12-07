/*
 * TIME CLOCK: faces too similar or below 75% — after insisting for a few seconds, confirms by CPF on the server.
 * `cpf.current.requesting` stays on while the CPF sheet is open (the face reading waits).
 */
import { findByCpf } from '@/api/employee';
import { errorMessage } from '@/utils/errors';
import { useRef, type RefObject } from 'react';
import type { Person } from '@/services/recognition';
import { type useApp } from '@/context/AppContext';
import { askCpf, CPF_DIGITS } from '@/context/appActions';
import { toast } from '@/components/Toast';
import { nowMs } from '@/utils/timeClock';
import { SECOND_MS } from '@/constants/time';

/** offline: the face reading does not ask for the CPF again for this long */
const OFFLINE_PAUSE_MS = 10 * SECOND_MS;
/** CPF sheet cancelled: not asked again for this long */
const CANCELLED_PAUSE_MS = 20 * SECOND_MS;
/** incomplete CPF: asked again after this long */
const INCOMPLETE_PAUSE_MS = 3 * SECOND_MS;
/** CPF check failed or did not match the faces: asked again after this long */
const REFUSED_PAUSE_MS = 5 * SECOND_MS;

interface CpfConfirmationDeps {
  appRef: RefObject<ReturnType<typeof useApp>>;
  retry: RefObject<{ since: number; n: number; at: number } | null>;
  recognizedNow: () => boolean;
  setHint: (h: string) => void;
}

export function useCpfConfirmation({ appRef, retry, recognizedNow, setHint }: CpfConfirmationDeps) {
  const cpf = useRef({ requesting: false, pausedUntil: 0 });

  async function confirmByCpf(candidates: Person[]): Promise<Person | null> {
    const state = cpf.current;
    if (state.requesting || nowMs() < state.pausedUntil || !candidates.length || recognizedNow())
      return null;
    const app = appRef.current;
    if (!app.online) {
      toast(
        'Rosto não confirmado e sem internet para conferir o CPF: tente de novo pelo rosto',
        'warn',
      );
      state.pausedUntil = nowMs() + OFFLINE_PAUSE_MS;
      return null;
    }
    state.requesting = true;
    setHint('Não deu para confirmar só pelo rosto — confirme pelo CPF');
    try {
      const cpfDigits = await askCpf(
        'Confirme pelo CPF',
        'Não deu para confirmar só pelo rosto. Digite seu CPF para registrar.',
        'Confirmar',
      );
      if (cpfDigits === null) {
        state.pausedUntil = nowMs() + CANCELLED_PAUSE_MS;
        retry.current = null;
        return null;
      }
      if (cpfDigits.length !== CPF_DIGITS) {
        toast('CPF incompleto', 'warn');
        state.pausedUntil = nowMs() + INCOMPLETE_PAUSE_MS;
        return null;
      }
      let pks = new Set<string>();
      try {
        const person = await findByCpf(app.api!, cpfDigits);
        pks = new Set((person?.employments ?? []).map((employment) => employment.pk));
      } catch (error) {
        toast(errorMessage(error), 'err');
        state.pausedUntil = nowMs() + REFUSED_PAUSE_MS;
        return null;
      }
      const who = candidates.find((c) => c.employments.some((v) => pks.has(v.pk))) ?? null;
      if (!who) {
        toast('CPF não confere com os rostos reconhecidos', 'err');
        state.pausedUntil = nowMs() + REFUSED_PAUSE_MS;
      }
      return who;
    } finally {
      state.requesting = false;
    }
  }

  return { cpf, confirmByCpf };
}
