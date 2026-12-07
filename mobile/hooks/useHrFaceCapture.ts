/* Camera, poses, saving (directly or in this device's queue) and removal of an employee's photo. */
import { errorMessage } from '@/utils/errors';
import { useRef, useState } from 'react';
import { useCameraPermissions } from 'expo-camera';
import { registerFace, removeFace } from '@/api/faces';
import { RequestError, isNetworkError } from '@/api/request';
import { normalize, personScore, pct } from '@/services/recognition';
import { saveFace, saveMeta, readFace } from '@/storage/database';
import { type PendingHrPhoto } from '@/services/sync';
import { MetaKey } from '@/storage/keys';
import { useApp } from '@/context/AppContext';
import { type Enrollment, type FaceEngineRef } from '@/types/faceEngine';
import { closestOther, type HrPerson, type ManagerSession } from '@/utils/hr';
import { HTTP_CONFLICT } from '@/constants/http';

/** closer than this to ANOTHER person the manager has to confirm (same lock as the server) */
const SIMILAR_FACE_DISTANCE = 0.3;

const POSES = [
  'Olhe de frente e fique parado',
  'Vire um pouco o rosto para a ESQUERDA',
  'Vire um pouco o rosto para a DIREITA',
  'Levante um pouco o queixo',
  'Abaixe um pouco o queixo',
  'Agora sorria, de frente',
];

export function useHrFaceCapture(
  person: HrPerson,
  session: ManagerSession,
  onClose: (changed: boolean) => void,
) {
  const app = useApp();
  const engine = useRef<FaceEngineRef>(null);
  const [permission, requestPermission] = useCameraPermissions();
  const [camera, setCamera] = useState<'user' | 'environment' | null>(null);
  const [ready, setReady] = useState(false);
  const [progress, setProgress] = useState('');
  const [result, setResult] = useState<Enrollment | null>(null);
  const [msg, setMsg] = useState('');
  const [busy, setBusy] = useState(false);
  const [similar, setSimilar] = useState<string | null>(null);
  const pk = person.id;

  async function openCamera(side: 'user' | 'environment') {
    if (!permission?.granted && !(await requestPermission()).granted)
      return setMsg('Sem permissão da câmera.');
    setReady(false);
    setResult(null);
    setCamera(side);
  }

  async function takePhoto() {
    if (!engine.current) return;
    setMsg('');
    setBusy(true);
    try {
      const enrollment = await engine.current.enroll(POSES, (text, vectors) =>
        setProgress(`${text} (${vectors} vetores)`),
      );
      setResult(enrollment);
      setCamera(null);
    } catch (error) {
      setMsg(errorMessage(error));
    } finally {
      setBusy(false);
      setProgress('');
    }
  }

  async function save(force = false) {
    if (!result) return;
    setBusy(true);
    setMsg('');
    try {
      if (session.online && app.api) {
        try {
          await registerFace(app.api, {
            grant: session.grant,
            pk,
            imageBase64: result.photo,
            descriptors: result.samples,
            force,
            takenAt: new Date().toISOString(),
          });
          return onClose(true);
        } catch (error) {
          if (error instanceof RequestError && error.status === HTTP_CONFLICT)
            return setSimilar(error.message);
          if (!isNetworkError(error)) throw error;
        }
      }
      await toQueue(force);
    } catch (error) {
      setMsg(errorMessage(error));
    } finally {
      setBusy(false);
    }
  }

  async function toQueue(force: boolean) {
    if (!result) return;
    // same lock as the server: face similar to ANOTHER person on this device (the manager confirms twins)
    if (!force) {
      const other = closestOther(app.people, pk, result.samples, (sample, descriptors) =>
        personScore(normalize(sample), descriptors),
      );
      if (other && other.distance < SIMILAR_FACE_DISTANCE)
        return setSimilar(
          `Muito parecido com o rosto de ${other.person.name} (${pct(other.distance)}%). Confira se a foto é do colaborador certo.`,
        );
    }
    const photo: PendingHrPhoto = {
      pk,
      name: person.name,
      imageBase64: result.photo,
      descriptors: result.samples,
      grant: session.grant,
      manager: session.manager,
      takenAt: new Date().toISOString(),
      force,
    };
    await saveMeta(MetaKey.hrPendingPhoto(pk), photo); // one per person: the newest replaces it
    const current = await readFace(pk);
    const descriptors = result.samples.map(normalize);
    await saveFace({
      pk,
      name: person.name,
      group: current?.group ?? null,
      employments: current?.employments?.length
        ? current.employments
        : [{ pk, payroll: person.payroll ?? null, badge: person.badge ?? null }],
      descriptors,
      baseCount: descriptors.length,
    });
    onClose(true);
  }

  async function remove() {
    if (!session.online || !app.api) return setMsg('Remover foto precisa de internet.');
    setBusy(true);
    try {
      await removeFace(app.api, session.grant, pk);
      onClose(true);
    } catch (error) {
      setMsg(errorMessage(error));
    } finally {
      setBusy(false);
    }
  }

  return {
    engine,
    pk,
    camera,
    setCamera,
    setReady,
    ready,
    progress,
    result,
    setResult,
    msg,
    busy,
    similar,
    setSimilar,
    openCamera,
    takePhoto,
    save,
    remove,
  };
}
