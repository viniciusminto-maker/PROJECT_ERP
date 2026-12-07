/* Quadro de assinatura (dedo, caneta ou mouse): desenha no canvas e devolve o PNG recortado */
import { useEffect, useRef } from "react";
import { useToast } from "../common/Toast";
import { inkBounds } from "../../utils/ppe/files";

export function useSignaturePad(onReady: (png: string) => void) {
  const cv = useRef<HTMLCanvasElement>(null);
  const strokes = useRef(0);
  const lastPos = useRef<{ x: number; y: number } | null>(null);
  const toast = useToast();
  useEffect(() => {
    const c = cv.current;
    if (!c) return;
    const dpr = window.devicePixelRatio || 1;
    c.width = c.clientWidth * dpr;
    c.height = c.clientHeight * dpr;
    const g = c.getContext("2d");
    if (!g) return;
    g.setTransform(dpr, 0, 0, dpr, 0, 0);
    g.lineWidth = 2.6;
    g.lineCap = g.lineJoin = "round";
    g.strokeStyle = "#0f172a";
  }, []);
  const pt = (e: React.PointerEvent) => {
    const r = e.currentTarget.getBoundingClientRect();
    return { x: e.clientX - r.left, y: e.clientY - r.top };
  };
  function handleConfirm() {
    const c = cv.current;
    const g = c?.getContext("2d");
    if (!c || !g) return;
    if (!strokes.current) return toast("Faça a assinatura no quadro.", "erro");
    const w = c.width,
      h = c.height,
      px = g.getImageData(0, 0, w, h).data;
    const { x0, y0, x1, y1 } = inkBounds(px, w, h);
    if (x1 <= x0) return onReady(c.toDataURL("image/png"));
    const m = 14,
      c2 = document.createElement("canvas");
    c2.width = x1 - x0 + m * 2;
    c2.height = y1 - y0 + m * 2;
    c2.getContext("2d")?.drawImage(
      c,
      x0 - m,
      y0 - m,
      c2.width,
      c2.height,
      0,
      0,
      c2.width,
      c2.height,
    );
    onReady(c2.toDataURL("image/png"));
  }
  const clear = () => {
    const c = cv.current;
    c?.getContext("2d")?.clearRect(0, 0, c.width, c.height);
    strokes.current = 0;
  };
  const onPointerDown = (e: React.PointerEvent<HTMLCanvasElement>) => {
    e.currentTarget.setPointerCapture(e.pointerId);
    lastPos.current = pt(e);
    strokes.current++;
    e.preventDefault();
  };
  const onPointerMove = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const a = lastPos.current;
    const g = cv.current?.getContext("2d");
    if (!a || !g) return;
    const b = pt(e);
    g.beginPath();
    g.moveTo(a.x, a.y);
    g.lineTo(b.x, b.y);
    g.stroke();
    lastPos.current = b;
  };
  const onPointerEnd = () => {
    lastPos.current = null;
  };
  return { cv, handleConfirm, clear, onPointerDown, onPointerMove, onPointerEnd };
}
