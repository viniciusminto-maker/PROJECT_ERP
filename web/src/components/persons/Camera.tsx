/* Câmera do cadastro de pessoa: tira a foto (JPEG) */
import { useCallback, useEffect, useRef, useState } from "react";
import { Notice } from "../common/Notice";
import { Modal } from "../common/Modal";

/* ---------- câmera ---------- */
export function Camera({
  onPhoto,
  onClose,
}: {
  onPhoto: (dataUrl: string) => void;
  onClose: () => void;
}) {
  const video = useRef<HTMLVideoElement>(null);
  const [error, setError] = useState("");
  const flow = useRef<MediaStream | null>(null);
  const stop = useCallback(() => {
    flow.current?.getTracks().forEach((t) => t.stop());
    flow.current = null;
  }, []);
  useEffect(() => {
    let alive = true;
    navigator.mediaDevices
      ?.getUserMedia({ video: { width: 640, height: 480 } })
      .then((s) => {
        if (!alive) return s.getTracks().forEach((t) => t.stop());
        flow.current = s;
        if (video.current) video.current.srcObject = s;
      })
      .catch(
        () =>
          alive && setError("Não foi possível abrir a câmera. Verifique a permissão do navegador."),
      );
    return () => {
      alive = false;
      stop();
    };
  }, [stop]);
  function capture() {
    const v = video.current;
    if (!v || !v.videoWidth) return;
    const c = document.createElement("canvas");
    c.width = v.videoWidth;
    c.height = v.videoHeight;
    c.getContext("2d")?.drawImage(v, 0, 0);
    stop();
    onPhoto(c.toDataURL("image/jpeg", 0.92));
  }
  return (
    <Modal
      title="Tirar foto"
      subtitle="Centralize o rosto e clique em Capturar."
      isOpen
      onClose={onClose}
      width={680}
      footer={
        <>
          <button type="button" className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button type="button" className="btn primary" onClick={capture} disabled={!!error}>
            <i className="ti ti-camera" /> Capturar
          </button>
        </>
      }
    >
      <video
        ref={video}
        autoPlay
        playsInline
        muted
        style={{ width: "100%", borderRadius: 10, background: "#000" }}
      />
      <Notice text={error} />
    </Modal>
  );
}
