/*
 * State and flow of the PUNCH screen: face reading (2 readings), AUTOMATIC CONFIRMATION (HR message → employment →
 * countdown → register) and releasing the screen. The screen (components/screens/TimeClockScreen) only draws.
 */
import { Mode } from '@/types/device';
import { MINUTE_MS } from '@/constants/time';
import { errorMessage } from '@/utils/errors';
import { useCallback, useEffect, useRef, useState } from 'react';
import { type LayoutChangeEvent } from 'react-native';
import { useCameraPermissions } from 'expo-camera';
import { router } from 'expo-router';
import {
  cpfCandidates,
  BadReadingReason,
  Confirmer,
  CPF_THRESHOLD,
  DecisionType,
  RECOGNIZE_THRESHOLD,
  pct,
  recognizeLocal,
  type Person,
  type Employment,
} from '@/services/recognition';
import { sample, reading, type Sample } from '@/services/nr1';
import { MAX_CPF_CANDIDATES } from '@/constants/recognition';
import { ALREADY_PUNCHED_MS, useApp } from '@/context/AppContext';
import { chooseEmployment } from '@/context/appActions';
import { employmentLabel } from '@/utils/employment';
import { useInactivity } from '@/hooks/useInactivity';
import { useCameraActivity } from '@/hooks/useCameraActivity';
import { useCpfConfirmation } from '@/hooks/useCpfConfirmation';
import { type FaceReading } from '@/types/faceEngine';
import {
  CANCEL_COOLDOWN_MS,
  CANCEL_RETURN_DELAY_MS,
  CONFIRMATION_LOOKUP_WAIT_MS,
  CountdownResult,
  NR1_MAX_SAMPLES,
  NR1_SAMPLE_INTERVAL_MS,
  PUNCH_TIMEOUT_MS,
  RECOGNITION_CHECK_MS,
  RECOGNIZED_MS,
  REGISTERED_NOTICE_MS,
  REGISTERED_RETURN_DELAY_MS,
  RETRY_WINDOW_MS,
  SubtitleStatus,
} from '@/constants/timeClock';
import { beep, beepCancel } from '@/services/sound';
import { toast } from '@/components/Toast';
import type { HrMessage } from '@/api/timeClock';
import { hrMessagesOf, markMessageRead, pendingDocumentsOf } from '@/services/timeClock';
import { nowMs, whenWas, type FaceBox } from '@/utils/timeClock';
import { brDate, timeWithSeconds } from '@/utils/dates';

const CPF_RETRY_MS = 3500;
const CPF_RETRY_N = 5;

/** a stored last punch up to this far in the future (clock drift) still counts */
const FUTURE_PUNCH_TOLERANCE_MS = MINUTE_MS;

export interface PunchConfirmation {
  person: Person;
  employment: Employment;
  latest: string | null;
  docs: number;
}

export interface PunchDone {
  time: string;
  date: string;
  name: string;
}

export function useTimeClock() {
  const app = useApp();
  const appRef = useRef(app);
  useEffect(() => {
    appRef.current = app;
  });
  const [permission, requestPermission] = useCameraPermissions();
  const [active, setActive] = useState(true);
  const [hint, setHint] = useState(() =>
    app.employee
      ? '✓ ' + app.employee.person.name
      : app.people.length
        ? 'Aproxime o rosto…'
        : 'Aguardando faces — conecte na rede uma vez',
  );
  const [sub, setSubText] = useState(() => app.company || 'Faça o reconhecimento facial');
  const [subStatus, setSubStatus] = useState<SubtitleStatus>(SubtitleStatus.Info);
  const setSub = (text: string, status: SubtitleStatus = SubtitleStatus.Info) => {
    setSubText(text);
    setSubStatus(status);
  };
  const [locked, setLocked] = useState(false);
  const [faceBox, setFaceBox] = useState<FaceBox | null>(null);
  const [size, setSize] = useState({ w: 0, h: 0 });
  const [message, setMessage] = useState<HrMessage | null>(null);
  const [pendingPunch, setPendingPunch] = useState<PunchConfirmation | null>(null);
  const [done, setDone] = useState<PunchDone | null>(null);
  const confirmer = useRef(new Confirmer());
  const flow = useRef({ active: false, key: '' as string, canceledUntil: 0 });
  const lastMatch = useRef<{ key: string; at: number } | null>(null);
  const retry = useRef<{ since: number; n: number; at: number } | null>(null);
  const endMessage = useRef<(() => void) | null>(null);
  const endConfirmation = useRef<((result: CountdownResult) => void) | null>(null);
  const nr1 = useRef<Sample[]>([]);
  const nr1At = useRef(0);
  const unlock = useRef<ReturnType<typeof setTimeout> | null>(null);

  const goToMenu = useCallback(
    () => (router.canDismiss() ? router.dismissTo('/menu') : router.replace('/menu')),
    [],
  );
  useInactivity(goToMenu, !!pendingPunch || !!message);

  useCameraActivity({
    onFocus: () => {
      setActive(true);
      flow.current.canceledUntil = 0;
      flow.current.key = '';
      return () => {
        setActive(false);
        if (unlock.current) clearTimeout(unlock.current);
      };
    },
    onAppState: (state) => {
      setActive(state === 'active');
      if (state === 'active') flow.current.canceledUntil = 0;
    },
    permission,
    requestPermission,
  });

  const recognizedNow = () => {
    const current = appRef.current.employee;
    const match = lastMatch.current;
    return !!(
      current &&
      match &&
      match.key === current.person.key &&
      nowMs() - match.at <= RECOGNIZED_MS
    );
  };

  const { cpf, confirmByCpf } = useCpfConfirmation({ appRef, retry, recognizedNow, setHint });

  // 5 s without recognizing: kiosk releases for the next person; personal stays signed in but needs the face again
  useEffect(() => {
    const timer = setInterval(() => {
      const current = appRef.current.employee;
      if (!current || flow.current.active || recognizedNow()) return;
      if (appRef.current.device?.mode === Mode.Kiosk) {
        appRef.current.signOut();
        setLocked(false);
        setHint('Aproxime o rosto…');
        setSub('Faça o reconhecimento facial');
        return;
      }
      setLocked((wasLocked) => {
        if (wasLocked) {
          setHint('Aproxime o rosto para registrar…');
          setSub(current.person.name + ' — aproxime o rosto');
        }
        return false;
      });
    }, RECOGNITION_CHECK_MS);
    return () => clearInterval(timer);
  }, []);

  /* ---------- HR message (before the countdown) ---------- */
  function showMessage(message: HrMessage, pk: string): Promise<void> {
    return new Promise((ok) => {
      endMessage.current = () => {
        setMessage(null);
        endMessage.current = null;
        markMessageRead(appRef.current.api, message, pk);
        ok();
      };
      setMessage(message);
    });
  }

  /* ---------- AUTOMATIC CONFIRMATION ---------- */
  async function startConfirmation(person: Person, currentEmployment: Employment | undefined) {
    const state = flow.current;
    if (state.active) return;
    if (state.key === person.key && nowMs() < state.canceledUntil) return;
    const latest = await appRef.current.lastPunchOf(person);
    const lastValid =
      latest && new Date(latest).getTime() <= nowMs() + FUTURE_PUNCH_TOLERANCE_MS ? latest : null;
    if (lastValid && nowMs() - new Date(lastValid).getTime() < ALREADY_PUNCHED_MS) {
      setHint('✓ Ponto já registrado ' + whenWas(lastValid));
      return;
    }
    state.active = true;
    state.key = person.key;
    try {
      const firstPk = currentEmployment?.pk ?? person.employments[0]?.pk ?? '';
      // HR messages and documents to sign asked at the same time, waiting at most CONFIRMATION_LOOKUP_WAIT_MS
      // (slower network: the device copy); before, one after the other with the whole request timeout each
      const session = appRef.current.api;
      const [messages, docs] = await Promise.all([
        hrMessagesOf(session, firstPk, CONFIRMATION_LOOKUP_WAIT_MS),
        pendingDocumentsOf(session, firstPk, CONFIRMATION_LOOKUP_WAIT_MS),
      ]);
      for (const message of messages) await showMessage(message, firstPk); // the HR message comes BEFORE the countdown
      const employment = await chooseEmployment(
        person,
        currentEmployment?.pk ?? firstPk,
        'Registrar ponto em:',
      );
      if (!employment) {
        state.canceledUntil = nowMs() + CANCEL_COOLDOWN_MS;
        return;
      }
      if (employment.pk !== currentEmployment?.pk) appRef.current.chooseEmployment(employment);
      nr1.current = []; // NR-1: the countdown starts sampling the expression now
      const result = await new Promise<CountdownResult>((ok) => {
        endConfirmation.current = (countdownResult) => {
          endConfirmation.current = null;
          setPendingPunch(null);
          ok(countdownResult);
        };
        setPendingPunch({ person: person, employment: employment, latest: lastValid, docs });
      });
      if (result === CountdownResult.Confirmed) await register(person, employment);
      else {
        nr1.current = []; // a cancelled punch produces no reading
        state.canceledUntil = nowMs() + CANCEL_COOLDOWN_MS;
        beepCancel();
        toast('Cancelado', 'warn');
        // release: back to the start screen (menu), same as after registering
        if (unlock.current) clearTimeout(unlock.current);
        unlock.current = setTimeout(goToMenu, CANCEL_RETURN_DELAY_MS);
      }
    } catch (error) {
      toast('Erro: ' + errorMessage(error), 'err');
    } finally {
      state.active = false;
    }
  }

  async function register(person: Person, employment: Employment) {
    const app = appRef.current;
    const face = employment.nr1 ? reading(nr1.current) : null;
    nr1.current = [];
    const punch = await app.registerPunch(face, PUNCH_TIMEOUT_MS);
    const punchedAt = new Date(punch.punchedAt);
    setDone({
      time: timeWithSeconds(punchedAt),
      date: brDate(punchedAt) + ' · horário do celular',
      name:
        person.name + (person.employments.length > 1 ? ' · ' + employmentLabel(employment) : ''),
    });
    beep();
    setTimeout(() => setDone(null), REGISTERED_NOTICE_MS);
    if (unlock.current) clearTimeout(unlock.current);
    unlock.current = setTimeout(goToMenu, REGISTERED_RETURN_DELAY_MS); // registered: frees the screen
  }

  /* ---------- reconhecimento ---------- */
  function retried(): boolean {
    const now = nowMs();
    const sequence = retry.current;
    if (!sequence || now - sequence.at > RETRY_WINDOW_MS)
      retry.current = { since: now, n: 0, at: now };
    const current = retry.current!;
    current.n++;
    current.at = now;
    return current.n >= CPF_RETRY_N && now - current.since >= CPF_RETRY_MS;
  }

  function identify(person: Person, dist: number, desc: number[], byCpf = false) {
    const app = appRef.current;
    retry.current = null;
    lastMatch.current = { key: person.key, at: nowMs() };
    const current = app.employee;
    if (current && current.person.key === person.key) {
      app.recognized(person, byCpf ? [] : desc, byCpf ? undefined : dist);
      setHint('✓ ' + person.name + ' — pronto para registrar');
      setLocked(true);
      startConfirmation(person, current.employment);
      return;
    }
    // personal mode: someone is already signed in on this phone, only the Sair button signs out (no automatic switch)
    if (current && app.device?.mode !== Mode.Kiosk) {
      setHint('Rosto de outra pessoa — use Sair no menu para trocar');
      setLocked(false);
      return;
    }
    app.recognized(person, byCpf ? [] : desc, byCpf ? undefined : dist);
    setHint('✓ ' + person.name + ' — ' + pct(dist) + '%');
    setLocked(true);
    if (person.employments.length > 1) setSub('Duplo vínculo — escolha ao registrar');
    else setSub('Reconhecido — registre seu ponto', SubtitleStatus.Recognized);
    startConfirmation(person, person.employments[0]);
  }

  const onRead = useCallback(
    (reading: FaceReading) => {
      const app = appRef.current;
      // face box (the 2.x canvas): blue while searching, green with someone signed in
      setFaceBox({ ...reading.box, vw: reading.vw, vh: reading.vh });
      // NR-1: reuses the SAME face reading during the countdown (only employments with NR-1 on)
      if (
        endConfirmation.current &&
        app.employee?.employment.nr1 &&
        nowMs() - nr1At.current > NR1_SAMPLE_INTERVAL_MS
      ) {
        nr1At.current = nowMs();
        const frameSample = sample(reading.landmarks, reading.score);
        if (frameSample) {
          nr1.current.push(frameSample);
          if (nr1.current.length > NR1_MAX_SAMPLES) nr1.current.shift();
        }
      }
      if (flow.current.active || cpf.current.requesting) {
        if (app.employee && lastMatch.current?.key === app.employee.person.key)
          lastMatch.current.at = nowMs();
        return;
      }
      if (!app.people.length)
        return setHint(
          app.online
            ? 'Baixando os rostos da empresa…'
            : 'Aguardando faces — conecte na rede uma vez',
        );
      const decision = confirmer.current.read(
        { descriptor: reading.descriptor, score: reading.score, width: reading.box.w },
        app.people,
      );
      const now = recognizedNow();
      switch (decision.type) {
        case DecisionType.BadReading:
          if (!now)
            setHint(
              decision.reason === BadReadingReason.TooFar
                ? 'Aproxime o rosto da câmera'
                : 'Olhe de frente para a câmera, com boa luz',
            );
          return;
        case DecisionType.Confirming:
          if (!now) setHint('Confirmando… fique parado');
          return;
        case DecisionType.LookAlikes: {
          // personal mode: if the owner of this phone is one of the look-alikes, it is them
          const current = app.employee;
          const owner =
            current && app.device?.mode !== Mode.Kiosk
              ? decision.candidates.find((x) => x.key === current.person.key)
              : null;
          if (owner) return identify(owner, RECOGNIZE_THRESHOLD, []);
          if (retried()) {
            confirmByCpf(decision.candidates.slice(0, MAX_CPF_CANDIDATES)).then(
              (q) => q && identify(q, CPF_THRESHOLD, [], true),
            );
            return;
          }
          if (!now) setHint('Fique parado, de frente, com boa luz…');
          return;
        }
        case DecisionType.NotRecognized: {
          const dist = decision.distance;
          if (dist != null && dist <= CPF_THRESHOLD && !now && retried()) {
            const candidates = cpfCandidates(recognizeLocal(reading.descriptor, app.people)).slice(
              0,
              MAX_CPF_CANDIDATES,
            );
            confirmByCpf(candidates).then((q) => q && identify(q, CPF_THRESHOLD, [], true));
            return;
          }
          if (!now && dist != null)
            setHint(
              dist <= 0.5
                ? `${pct(dist)}% — precisa de ${pct(RECOGNIZE_THRESHOLD)}%. Aproxime o rosto e fique parado`
                : `Não reconhecido — ${pct(dist)}%`,
            );
          return;
        }
        case DecisionType.Recognized:
          return identify(decision.person, decision.distance, decision.descriptor);
      }
    },
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [],
  );

  const onLayout = (event: LayoutChangeEvent) =>
    setSize({ w: event.nativeEvent.layout.width, h: event.nativeEvent.layout.height });
  const closeMessage = () => endMessage.current?.();
  const endCountdown: NonNullable<typeof endConfirmation.current> = (result) =>
    endConfirmation.current?.(result);

  return {
    app,
    permission,
    requestPermission,
    active,
    hint,
    sub,
    subStatus,
    locked,
    faceBox,
    setFaceBox,
    size,
    message,
    pendingPunch,
    done,
    goToMenu,
    onRead,
    onLayout,
    closeMessage,
    endCountdown,
  };
}
