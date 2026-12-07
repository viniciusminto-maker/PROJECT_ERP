/* Câmera: foto da pessoa (com o rosto) e, se pedir, do item */
import { Modal } from "../common/Modal";
import type { Photos } from "../../model/ppe";
import { useCamera } from "./useCamera";

export function Camera({
  title,
  askItem,
  onReady,
  onCancel,
}: {
  title: string;
  askItem: boolean;
  onReady: (f: Photos) => void;
  onCancel: () => void;
}) {
  const { video, front, setFront, step, msg, readyFlag, setReadyFlag, person, stop, toRemove } =
    useCamera(askItem, onReady);
  return (
    <Modal
      title={title}
      isOpen
      width={720}
      onClose={() => {
        stop();
        onCancel();
      }}
      footer={
        <>
          <button
            className="btn ghost"
            onClick={() => {
              stop();
              onCancel();
            }}
          >
            Cancelar
          </button>
          {step === 2 && person ? (
            <button
              className="btn ghost"
              onClick={() => {
                stop();
                onReady({ ...person, itemPhoto: null });
              }}
            >
              Pular foto do item
            </button>
          ) : null}
          <button
            className="btn ghost"
            title="Trocar câmera (frente/trás)"
            onClick={() => {
              setReadyFlag(false);
              setFront(!front);
            }}
          >
            <i className="ti ti-camera-rotate" />
          </button>
          <button className="btn primary" disabled={!readyFlag} onClick={toRemove}>
            <i className="ti ti-camera" />{" "}
            {step === 1 ? "Tirar foto da pessoa" : "Tirar foto do item"}
          </button>
        </>
      }
    >
      <div className="epi-cam-passos">
        <span className={step === 1 ? "on" : ""}>1 · Foto da pessoa</span>
        {askItem ? (
          <span className={step === 2 ? "on" : ""}>2 · Foto do item (opcional)</span>
        ) : null}
      </div>
      <div className="epi-cam">
        <video ref={video} autoPlay playsInline muted className={front ? "espelho" : ""} />
        <div className="epi-cam-msg">{msg}</div>
      </div>
      <div className="epi-cam-fotos">
        <div>
          {person ? (
            <>
              <img src={person.photo} alt="" />
              <small>
                Pessoa{" "}
                {person.faceDescriptor ? "✓ rosto lido" : "— rosto não lido (segue assim mesmo)"}
              </small>
            </>
          ) : (
            <small>Pessoa</small>
          )}
        </div>
        {askItem ? (
          <div>
            <small>Item</small>
          </div>
        ) : null}
      </div>
    </Modal>
  );
}
