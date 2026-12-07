/*
 * GATE (.gate of app 2.x): before showing employee data (timesheet, receipts, documents, PPE) the app ALWAYS reads
 * the face — only a recognition from right now (RECOGNIZED_MS) is reused. More than one employment: pick one in a
 * sheet. Also: enter by CPF (checked on the server) and, idle for a while, back to the menu.
 */
import { findByCpf, type CpfPerson } from '@/api/employee';
import { isNetworkError } from '@/api/request';
import { Mode } from '@/types/device';
import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useCameraPermissions } from 'expo-camera';
import { router } from 'expo-router';
import {
  BadReadingReason,
  Confirmer,
  DecisionType,
  type Person,
  type Employment,
} from '@/services/recognition';
import { useApp } from '@/context/AppContext';
import { askCpf, chooseEmployment, CPF_DIGITS } from '@/context/appActions';
import { SECOND_MS } from '@/constants/time';
import { LOOK_AT_CAMERA_HINT_MS, RECOGNIZED_MS } from '@/constants/timeClock';
import { employmentSubtitle, employmentTitle, formatCnpj, isFullCnpj } from '@/utils/employment';
import { useInactivity } from '@/hooks/useInactivity';
import { FaceEngine, type FaceReading } from '@/components/face/FaceEngine';
import { Button, ButtonType } from './base';
import { Icon } from './Icon';
import { toast } from './Toast';

/** what the gate protects */
export const GateMode = {
  Timesheet: 'timesheet',
  Receipts: 'receipts',
  Documents: 'documents',
  Ppe: 'ppe',
  /** people manager (face photos) */
  People: 'people',
} as const;
export type GateMode = (typeof GateMode)[keyof typeof GateMode];

const TO_SEE: Record<GateMode, string> = {
  timesheet: 'o espelho de ponto.',
  documents: 'os documentos.',
  ppe: 'os seus EPIs.',
  receipts: 'os comprovantes.',
  people: 'as fotos dos colaboradores (gestor de pessoas).',
};

export function Gate({
  mode,
  children,
  onExpire,
}: {
  mode: GateMode;
  children: ReactNode;
  onExpire?: () => void;
}) {
  const app = useApp();
  const { employee, device, people } = app;
  const kiosk = device?.mode === Mode.Kiosk;
  const [unlocked, setUnlocked] = useState(false);
  const [gate, setGate] = useState(false);
  const [msg, setMsg] = useState('Olhe para a câmera.');
  const [errorMsg, setErrorMsg] = useState(false);
  const [permission, requestPermission] = useCameraPermissions();
  const confirmer = useRef(new Confirmer());
  const deciding = useRef(false);
  const lastTime = useRef(0);

  const back = useCallback(
    () => (onExpire ? onExpire() : router.canGoBack() ? router.back() : router.replace('/menu')),
    [onExpire],
  );
  useInactivity(back);

  // after reading the face: with two employments the person chooses one (company, CNPJ, role, payroll) before the data shows
  const openLookup = useCallback(
    async (person: Person, current?: Employment) => {
      setGate(false);
      if (person.employments.length > 1) {
        const employment = await chooseEmployment(
          person,
          current?.pk,
          'Qual vínculo você quer consultar?',
          'Escolha o vínculo para ver ' + TO_SEE[mode],
        );
        if (!employment) return back();
        app.chooseEmployment(employment);
      }
      setUnlocked(true);
    },
    [app, mode, back],
  );

  // on open: recognized just now (5 s) goes straight in; otherwise the gate reads the face
  const start = useRef(false);
  useEffect(() => {
    if (start.current) return;
    start.current = true;
    const timer = setTimeout(() => {
      if (employee && Date.now() - employee.recognizedAt <= RECOGNIZED_MS)
        openLookup(employee.person, employee.employment);
      else setGate(true);
    }, 0);
    return () => clearTimeout(timer);
  }, [employee, openLookup]);

  useEffect(() => {
    if (gate && permission && !permission.granted && permission.canAskAgain) requestPermission();
  }, [gate, permission, requestPermission]);

  const onRead = useCallback(
    (reading: FaceReading) => {
      if (deciding.current) return;
      lastTime.current = Date.now();
      setErrorMsg(false);
      const decision = confirmer.current.read(
        { descriptor: reading.descriptor, score: reading.score, width: reading.box.w },
        people,
      );
      if (decision.type === DecisionType.BadReading)
        return setMsg(
          decision.reason === BadReadingReason.TooFar
            ? 'Aproxime o rosto da câmera.'
            : 'Olhe de frente, com boa luz.',
        );
      if (decision.type === DecisionType.Confirming) return setMsg('Confirmando… fique parado.');
      let person: Person | null = null;
      let desc: number[] = [];
      if (decision.type === DecisionType.Recognized) {
        person = decision.person;
        desc = decision.descriptor;
      } else if (decision.type === DecisionType.LookAlikes) {
        // personal mode: if the owner of this phone is one of the look-alikes, it is them
        person =
          !kiosk && employee
            ? (decision.candidates.find((c) => c.key === employee.person.key) ?? null)
            : null;
        if (!person) return setMsg('Não reconhecido — fique parado, de frente.');
      } else
        return setMsg(
          people.length
            ? 'Não reconhecido. Aproxime o rosto e fique parado.'
            : 'Sem rostos no aparelho: conecte na internet uma vez',
        );
      // personal mode: only the owner of the phone can look up data
      if (!kiosk && employee && employee.person.key !== person.key) {
        setErrorMsg(true);
        return setMsg('Rosto de outra pessoa. Só o titular deste celular pode consultar.');
      }
      deciding.current = true;
      app.recognized(person, desc);
      openLookup(
        person,
        employee?.person.key === person.key ? employee.employment : undefined,
      ).finally(() => {
        deciding.current = false;
      });
    },
    [people, kiosk, employee, app, openLookup],
  );

  useEffect(() => {
    if (!gate) return;
    const timer = setInterval(() => {
      if (Date.now() - lastTime.current > LOOK_AT_CAMERA_HINT_MS) setMsg('Olhe para a câmera…');
    }, SECOND_MS);
    return () => clearInterval(timer);
  }, [gate]);

  // without the face: types the CPF; the server returns the active employments. Personal mode: only the owner's CPF
  async function byCpf() {
    const cpf = await askCpf(
      'Consultar pelo CPF',
      `Digite seu CPF para ver ${mode === GateMode.Timesheet ? 'o espelho de ponto' : mode === GateMode.Ppe ? 'os seus EPIs' : 'os seus documentos'}.`,
      'Entrar',
    );
    if (cpf === null) return;
    if (cpf.length !== CPF_DIGITS) return toast('CPF incompleto', 'warn');
    if (!app.api) return;
    let found: CpfPerson | null = null;
    try {
      found = await findByCpf(app.api, cpf);
    } catch (error) {
      return toast(
        error instanceof Error && !isNetworkError(error)
          ? error.message
          : 'Sem internet e CPF não encontrado neste aparelho',
        'err',
      );
    }
    if (!found) return toast('Sem internet e CPF não encontrado neste aparelho', 'err');
    const pks = new Set(found.employments.map((employment) => employment.pk));
    const same = employee && employee.person.employments.some((v) => pks.has(v.pk));
    if (!kiosk && employee && !same) return toast('Este CPF não é do titular deste celular', 'err');
    const person: Person =
      same && employee
        ? employee.person
        : (people.find((x) => x.employments.some((v) => pks.has(v.pk))) ?? {
            key: found.key || 'cpf:' + cpf.slice(-4),
            name: found.name,
            descriptors: [],
            base: [],
            employments: found.employments,
          });
    app.recognized(person, []);
    openLookup(person, same && employee ? employee.employment : undefined);
  }

  return (
    <View style={{ flex: 1 }}>
      {unlocked ? children : null}
      {gate ? (
        <View style={styles.gate}>
          <View style={styles.cam}>
            {permission?.granted ? <FaceEngine active={gate} onReading={onRead} /> : null}
          </View>
          <Text style={styles.h3}>Confirme sua face</Text>
          <Text style={[styles.p, errorMsg && { color: '#ef4444' }]}>{msg}</Text>
          {/* people manager: only by face (the server requires the face credential; CPF does not grant access) */}
          {mode !== GateMode.Receipts && mode !== GateMode.People ? (
            <Button
              title={mode === GateMode.Ppe ? 'Entrar pelo CPF' : 'Consultar pelo CPF'}
              icon="key"
              type={ButtonType.Secondary}
              onPress={byCpf}
              style={[styles.bt, { marginBottom: 8 }]}
            />
          ) : null}
          <Button
            title="Voltar"
            icon="back"
            type={ButtonType.Outline}
            onPress={back}
            style={styles.bt}
          />
        </View>
      ) : null}
    </View>
  );
}

/** employment being viewed (only with two employments, .vinc-atual): which one and the "Trocar" button */
export function CurrentEmployment({ onSwitch }: { onSwitch?: () => void }) {
  const app = useApp();
  const current = app.employee;
  if (!current || current.person.employments.length <= 1) return null;
  const employment = current.employment;
  return (
    <View style={styles.employment}>
      <View style={styles.employmentNumber}>
        <Text style={styles.employmentNumberText}>{employment.number ?? ''}</Text>
      </View>
      <View style={{ flex: 1, minWidth: 0 }}>
        <Text style={styles.employmentTitle}>{employmentTitle(employment)}</Text>
        {isFullCnpj(employment.cnpj) ? (
          <Text style={styles.employmentSub}>CNPJ {formatCnpj(employment.cnpj)}</Text>
        ) : null}
        <Text style={styles.employmentSub}>{employmentSubtitle(employment)}</Text>
      </View>
      <Pressable
        style={styles.chip}
        accessibilityRole="button"
        onPress={async () => {
          const chosen = await chooseEmployment(
            current.person,
            employment.pk,
            'Qual vínculo você quer consultar?',
            'Os dados mostrados passam a ser deste vínculo.',
          );
          if (chosen) {
            app.chooseEmployment(chosen);
            onSwitch?.();
          }
        }}
      >
        <Icon name="swap" size={14} color="#0f766e" />
        <Text style={styles.chipText}>Trocar</Text>
      </Pressable>
    </View>
  );
}

const styles = StyleSheet.create({
  // .gate of 2.x in the dark theme (the light background made the white text unreadable)
  gate: {
    ...StyleSheet.absoluteFill,
    zIndex: 10,
    backgroundColor: 'rgba(15,22,36,0.98)',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 16,
    padding: 24,
  },
  cam: {
    width: 220,
    height: 280,
    borderRadius: 22,
    overflow: 'hidden',
    backgroundColor: '#0f1621',
    borderWidth: 3,
    borderColor: '#fff',
    shadowColor: '#000',
    shadowOpacity: 0.45,
    shadowRadius: 16,
    shadowOffset: { width: 0, height: 12 },
    elevation: 12,
  },
  h3: { fontSize: 17, fontWeight: '800', color: '#eef2f8', textAlign: 'center' },
  p: { color: '#9aa7bd', fontSize: 13, maxWidth: 280, lineHeight: 19.5, textAlign: 'center' },
  bt: { width: '100%', maxWidth: 260 },
  // .vinc-atual
  employment: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    paddingVertical: 12,
    paddingHorizontal: 14,
    marginBottom: 12,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: 'rgba(31,195,164,0.24)',
    backgroundColor: '#172033',
  },
  employmentNumber: {
    width: 38,
    height: 38,
    borderRadius: 12,
    backgroundColor: '#12a58a',
    alignItems: 'center',
    justifyContent: 'center',
  },
  employmentNumberText: { color: '#fff', fontWeight: '800', fontSize: 16 },
  employmentTitle: { color: '#eef2f8', fontSize: 14.5, fontWeight: '700' },
  employmentSub: { color: '#9aa7bd', fontSize: 11.5 },
  chip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingVertical: 4,
    paddingHorizontal: 10,
    borderRadius: 999,
    backgroundColor: 'rgba(31,195,164,0.14)',
  },
  chipText: { color: '#5eead4', fontSize: 11.5, fontWeight: '700' },
});
