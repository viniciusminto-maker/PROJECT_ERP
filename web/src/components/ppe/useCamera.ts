/* Câmera do EPI: abre o vídeo (frente/trás), tira a foto da pessoa (lendo o rosto) e, se pedir, a do item */
import { useCallback, useEffect, useRef, useState } from "react";
import { errorText } from "../../utils/format";
import { descriptor } from "../../service/faceRecognition";
import type { Photos } from "../../model/ppe";

export function useCamera(askItem: boolean, onReady: (f: Photos) => void) {
  const video = useRef<HTMLVideoElement>(null);
  const flow = useRef<MediaStream | null>(null);
  const [front, setFront] = useState(true);
  const [step, setStep] = useState<1 | 2>(1);
  const [msg, setMsg] = useState("Abrindo a câmera…");
  const [readyFlag, setReadyFlag] = useState(false);
  const [person, setPerson] = useState<Omit<Photos, "itemPhoto"> | null>(null);
  const stop = useCallback(() => {
    flow.current?.getTracks().forEach((t) => t.stop());
    flow.current = null;
  }, []);
  useEffect(() => {
    let alive = true;
    stop();
    navigator.mediaDevices
      ?.getUserMedia({
        video: {
          facingMode: front ? "user" : "environment",
          width: { ideal: 960 },
          height: { ideal: 720 },
        },
        audio: false,
      })
      .then(async (s) => {
        if (!alive) return s.getTracks().forEach((t) => t.stop());
        flow.current = s;
        if (video.current) {
          video.current.srcObject = s;
          await video.current.play().catch(() => {});
        }
        setReadyFlag(true);
        setMsg(
          step === 1
            ? "Enquadre o rosto da pessoa e toque em Tirar foto"
            : "Mostre o item para a câmera e toque em Tirar foto",
        );
      })
      .catch((e: unknown) => alive && setMsg("Não foi possível abrir a câmera: " + errorText(e)));
    return () => {
      alive = false;
      stop();
    };
  }, [front, step, stop]);
  const frame = () => {
    const v = video.current;
    const c = document.createElement("canvas");
    c.width = v?.videoWidth || 960;
    c.height = v?.videoHeight || 720;
    if (v) c.getContext("2d")?.drawImage(v, 0, 0, c.width, c.height);
    return c.toDataURL("image/jpeg", 0.85);
  };
  async function toRemove() {
    if (step === 1) {
      setReadyFlag(false);
      setMsg("Lendo o rosto…");
      const photo = frame();
      let d: number[] | null = null;
      try {
        d = await descriptor(photo);
      } catch {
        d = null;
      }
      if (!askItem) {
        stop();
        return onReady({ photo, faceDescriptor: d, itemPhoto: null });
      }
      setPerson({ photo, faceDescriptor: d });
      setStep(2);
      setFront(false);
    } else if (person) {
      const item = frame();
      stop();
      onReady({ ...person, itemPhoto: item });
    }
  }
  return { video, front, setFront, step, msg, readyFlag, setReadyFlag, person, stop, toRemove };
}
