/*
 * EPI › Entregar e devolver (tela principal): busca a pessoa (nome, crachá ou pelo rosto) -> os itens do cargo já vêm
 * marcados (nunca recebeu ou troca vencendo em 7 dias) -> de qual estoque sai -> fotos ou senha -> assinatura -> termo.
 */
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Modal } from "../common/Modal";
import { Camera } from "./Camera";
import { DeliveryPerson } from "./DeliveryPerson";
import { WorkerSearch } from "./WorkerSearch";
import { useDeliver } from "./useDeliver";

export function Deliver() {
  const { supportData, error, pk, face, setFace, faceOptions, setFaceOptions, toFace, handleOpen } =
    useDeliver();

  return (
    <>
      <PageHeader
        title="Entregar e devolver"
        text="Busque a pessoa: os itens do cargo dela já aparecem. Tire a foto e pronto — o termo sai sozinho."
      />
      <WorkerSearch
        onChoose={(c) => handleOpen(c.personId)}
        extra={
          <button
            type="button"
            className="btn ghost"
            title="Buscar a pessoa pelo rosto (câmera)"
            style={{ flex: "none" }}
            onClick={() => setFace(true)}
          >
            <i className="ti ti-face-id" /> Pelo rosto
          </button>
        }
      />
      <Notice text={error} type="warn" />
      {pk && supportData ? <DeliveryPerson key={pk} pk={pk} supportData={supportData} /> : null}
      {face ? (
        <Camera
          title="Buscar pelo rosto"
          askItem={false}
          onCancel={() => setFace(false)}
          onReady={(f) => void toFace(f.faceDescriptor)}
        />
      ) : null}
      <Modal
        title={faceOptions?.title ?? ""}
        isOpen={!!faceOptions}
        width={560}
        onClose={() => setFaceOptions(null)}
      >
        <div className="epi-sug estatica">
          {faceOptions?.ops.map((o) => (
            <button
              type="button"
              key={o.employeeId}
              onClick={() => {
                setFaceOptions(null);
                handleOpen(o.employeeId);
              }}
            >
              <b>{o.name}</b>
              <small>{o.detail}</small>
            </button>
          ))}
        </div>
      </Modal>
    </>
  );
}
