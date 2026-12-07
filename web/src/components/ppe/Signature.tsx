/* Quadro de assinatura (dedo, caneta ou mouse): PNG recortado */
import { Modal } from "../common/Modal";
import { useSignaturePad } from "./useSignaturePad";

export function Signature({
  title,
  who,
  onReady,
  onCancel,
}: {
  title: string;
  who: string;
  onReady: (png: string) => void;
  onCancel: () => void;
}) {
  const { cv, handleConfirm, clear, onPointerDown, onPointerMove, onPointerEnd } =
    useSignaturePad(onReady);
  return (
    <Modal
      title={
        <>
          <i className="ti ti-signature" /> {title}
        </>
      }
      isOpen
      width={640}
      onClose={onCancel}
      footer={
        <>
          <button className="btn ghost" onClick={onCancel}>
            Cancelar
          </button>
          <button className="btn ghost" onClick={clear}>
            <i className="ti ti-eraser" /> Limpar
          </button>
          <button className="btn primary" onClick={handleConfirm}>
            <i className="ti ti-check" /> Confirmar assinatura
          </button>
        </>
      }
    >
      <p className="muted" style={{ margin: "0 0 10px" }}>
        {who} assina no quadro abaixo (dedo, caneta ou mouse). A assinatura vai para o termo.
      </p>
      <div className="epi-ass">
        <canvas
          ref={cv}
          onPointerDown={onPointerDown}
          onPointerMove={onPointerMove}
          onPointerUp={onPointerEnd}
          onPointerCancel={onPointerEnd}
        />
        <div className="lin" />
        <small>Assine acima da linha</small>
      </div>
    </Modal>
  );
}
