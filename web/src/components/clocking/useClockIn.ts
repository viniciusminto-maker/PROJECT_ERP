/* Câmera, prova de vivacidade (virar a cabeça), reconhecimento e registro do ponto pelo site */
import { useEffect, useRef, useState } from "react";
import { blobUrl } from "../../service/api";
import { clockingService } from "../../service/clocking";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { engine } from "../../service/faceRecognition";
import { measure, type FaceExpression } from "../../utils/clocking/faceExpression";
import { confidence, isNewRecord } from "../../utils/clocking/clockIn";
import type { Best, Phase, Receipt, Recognition } from "../../model/clocking";

/** estado e ações da tela Bater Ponto */
export function useClockIn() {
  const toast = useToast();
  const video = useRef<HTMLVideoElement>(null);
  const screen = useRef<HTMLCanvasElement>(null);
  const flow = useRef<MediaStream | null>(null);
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const alive = useRef({
    ativo: false,
    passo: 1,
    base: null as number | null,
    lado: 0,
    inicio: 0,
    visto: 0,
    vistos: 0,
  });
  const confirming = useRef(false);
  const lastRecord = useRef<{ pk: number; em: number } | null>(null);
  const expression = useRef<{ m: FaceExpression | null; em: number }>({ m: null, em: 0 });
  const [phase, setPhase] = useState<Phase>("parada");
  const [notice, setNotice] = useState<{ text: string; ok?: boolean }>({
    text: "Nenhum rosto detectado",
  });
  const [who, setWho] = useState<{ b: Best; foto: string | null; conf: number } | null>(null);
  const [pendingConfirm, setPendingConfirm] = useState<{
    b: Best;
    foto: string | null;
    vinc: string;
  } | null>(null);
  const [comp, setComp] = useState<{ employeeId: number; c: Receipt } | null>(null);
  const [summaryPk, setSummaryPk] = useState<number | null>(null);
  const [error, setError] = useState("");

  function stop() {
    if (timer.current) clearTimeout(timer.current);
    timer.current = null;
    flow.current?.getTracks().forEach((t) => t.stop());
    flow.current = null;
    if (video.current) video.current.srcObject = null;
    alive.current = { ativo: false, passo: 1, base: null, lado: 0, inicio: 0, visto: 0, vistos: 0 };
    setPhase("parada");
    setWho(null);
    setNotice({ text: "Nenhum rosto detectado" });
  }
  useEffect(
    () => () => {
      if (timer.current) clearTimeout(timer.current);
      flow.current?.getTracks().forEach((t) => t.stop());
    },
    [],
  );

  async function enable() {
    setError("");
    setPhase("carregando");
    try {
      const fa = await engine();
      const s = await navigator.mediaDevices.getUserMedia({
        audio: false,
        video: { facingMode: "user", width: { ideal: 1280 }, height: { ideal: 720 } },
      });
      flow.current = s;
      const v = video.current;
      if (!v) return;
      v.srcObject = s;
      await v.play().catch(() => {});
      alive.current = {
        ativo: false,
        passo: 1,
        base: null,
        lado: 0,
        inicio: 0,
        visto: 0,
        vistos: 0,
      };
      setPhase("procurando");
      const opt = new fa.TinyFaceDetectorOptions({ inputSize: 416, scoreThreshold: 0.65 });
      const nextItem = (ms: number) => {
        if (flow.current) timer.current = setTimeout(step, ms);
      };
      const restart = () => {
        alive.current = { ...alive.current, ativo: false, passo: 1, base: null, vistos: 0 };
        setPhase("procurando");
      };
      const step = async () => {
        const el = video.current,
          cv = screen.current;
        if (!flow.current || !el || !cv) return;
        const vw = el.videoWidth,
          vh = el.videoHeight;
        if (!vw || !vh || confirming.current) return nextItem(300);
        const r = el.getBoundingClientRect();
        cv.width = Math.round(r.width);
        cv.height = Math.round(r.height);
        const g = cv.getContext("2d");
        try {
          const detail = await fa
            .detectSingleFace(el, opt)
            .withFaceLandmarks()
            .withFaceDescriptor();
          g?.clearRect(0, 0, cv.width, cv.height);
          const L = alive.current;
          if (!detail) {
            if (L.ativo && performance.now() - L.visto > 2000) restart();
            return nextItem(300);
          }
          L.visto = performance.now();
          const b = detail.detection.box;
          const k = Math.max(cv.width / vw, cv.height / vh);
          const ox = (cv.width - vw * k) / 2,
            oy = (cv.height - vh * k) / 2;
          if (g) {
            g.strokeStyle = L.ativo ? "#FBBF24" : "#10B981";
            g.lineWidth = 3;
            g.strokeRect(ox + b.x * k, oy + b.y * k, b.width * k, b.height * k);
          }
          if (!L.ativo) {
            L.vistos += 1;
            if (L.vistos >= 2) {
              Object.assign(L, {
                ativo: true,
                passo: 1,
                base: null,
                lado: 0,
                inicio: performance.now(),
              });
              setPhase("desafio1");
            }
            return nextItem(250);
          }
          if (performance.now() - L.inicio > 9000) {
            restart();
            return nextItem(300);
          }
          // vivacidade: o nariz anda para um lado e depois para o outro
          const nose = detail.landmarks.positions[30];
          const minimum = Math.max(60, b.width) * 0.08;
          if (nose) {
            if (L.base === null) L.base = nose.x;
            else {
              const delta = nose.x - L.base;
              if (L.passo === 1 && Math.abs(delta) >= minimum) {
                Object.assign(L, {
                  passo: 2,
                  lado: Math.sign(delta),
                  base: nose.x,
                  inicio: performance.now(),
                });
                setPhase("desafio2");
              } else if (
                L.passo === 2 &&
                Math.abs(delta) >= minimum &&
                Math.sign(delta) === -L.lado
              ) {
                setPhase("identificando");
                expression.current = {
                  m: measure(detail.landmarks.positions, b.width, detail.detection.score),
                  em: Date.now(),
                };
                const res = await clockingService.recognize(Array.from(detail.descriptor));
                restart();
                await show(res);
              }
            }
          }
        } catch {
          /* uma leitura falhou: tenta a próxima */
        }
        nextItem(260);
      };
      void step();
    } catch (e) {
      setPhase("parada");
      setError("Câmera: " + errorText(e));
    }
  }

  async function show(r: Recognition) {
    const b = r.best;
    // sem reconhecimento não mostra ninguém (o rosto mais parecido é de outro colaborador)
    if (!r.matched || !b) {
      setWho(null);
      setNotice({ text: "⚠️ Rosto não reconhecido — ajuste a posição e a luz" });
      return;
    }
    const confirmData = confidence(b.distance);
    const photo = await blobUrl(`/api/persons/${b.employeeId}/image?w=400`).catch(() => null);
    setWho({ b, foto: photo, conf: confirmData });
    setNotice({ text: `✅ Reconhecido — ${confirmData.toFixed(0)}%`, ok: true });
    const now = Date.now();
    if (isNewRecord(lastRecord.current, b.employeeId, now)) {
      lastRecord.current = { pk: b.employeeId, em: now };
      confirming.current = true;
      setPendingConfirm({ b, foto: photo, vinc: String(b.employeeId) });
    }
  }
  function closeConfirm() {
    confirming.current = false;
    setPendingConfirm(null);
  }
  async function register(employee: string) {
    closeConfirm();
    const f = expression.current;
    const face = f.m && Date.now() - f.em < 60_000 ? f.m : null; // feição do reconhecimento (até 60 s antes)
    try {
      const employeeId = Number(employee);
      const r = await clockingService.register(employeeId, "WEB-FACE", face);

      const happy = face?.quadro?.titulo === "Feição feliz";
      toast(
        r.nr1
          ? `✅ Ponto registrado · NR-1 ${Math.round(r.nr1.serenity)}%${happy ? " · feição feliz" : ""} (${r.nr1.band})`
          : "✅ Ponto registrado",
        "ok",
      );
      expression.current = { m: null, em: 0 };
      setWho(null);
      setNotice({ text: "Nenhum rosto detectado" });
      setSummaryPk(employeeId);
      if (r.receipt) setComp({ employeeId, c: r.receipt });
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return {
    video,
    screen,
    phase,
    notice,
    who,
    pendingConfirm,
    setPendingConfirm,
    comp,
    setComp,
    summaryPk,
    error,
    stop,
    enable,
    closeConfirm,
    register,
  };
}
