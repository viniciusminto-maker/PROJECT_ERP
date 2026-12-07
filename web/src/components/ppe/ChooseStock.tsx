/* requisição pendente: de qual estoque sai (cada estoque mostra o saldo de cada item) */
import { useEffect, useState } from "react";
import { ppeService } from "../../service/ppe";
import { Notice } from "../common/Notice";
import { errorText } from "../../utils/format";
import { Modal } from "../common/Modal";
import { balanceIn, onlyActive } from "../../utils/ppe/materials";
import type { Material, MovementDetail, SupportData } from "../../model/ppe";

export function ChooseStock({
  id,
  supportData,
  current,
  onChoose,
  onCancel,
}: {
  id: number;
  supportData: SupportData;
  current: string;
  onChoose: (a: string) => void;
  onCancel: () => void;
}) {
  const [detail, setDetail] = useState<MovementDetail | null>(null);
  const [cat, setCat] = useState<Map<number, Material>>(new Map());
  const [esc, setEsc] = useState(current);
  const [error, setError] = useState("");
  useEffect(() => {
    ppeService
      .movement(id)
      .then(setDetail)
      .catch((e: unknown) => setError(errorText(e)));
    ppeService
      .materials()
      .then((r) => setCat(new Map(r.map((m) => [m.id, m]))))
      .catch(() => {});
  }, [id]);
  return (
    <Modal
      title="De qual estoque sai?"
      isOpen
      width={560}
      onClose={onCancel}
      footer={
        <>
          <button className="btn ghost" onClick={onCancel}>
            Cancelar
          </button>
          <button className="btn primary" disabled={!esc} onClick={() => onChoose(esc)}>
            Continuar
          </button>
        </>
      }
    >
      <Notice text={error} type="warn" />
      <div className="epi-est-esc">
        {onlyActive(supportData).map((a) => (
          <label key={a.code} className="epi-est-op">
            <input type="radio" checked={esc === a.code} onChange={() => setEsc(a.code)} />
            <span>
              <b>{a.description}</b>
              <ul>
                {(detail?.items ?? []).map((i) => {
                  const m = cat.get(i.materialId);
                  const nn = balanceIn(m, a.code);
                  const ok = m?.controlsStock === false || nn >= i.quantity;
                  return (
                    <li key={i.materialId} className={ok ? "" : "falta"}>
                      {i.description || m?.description}:{" "}
                      <b>{m?.controlsStock === false ? "sem controle" : nn}</b>{" "}
                      <small>(precisa {i.quantity})</small>
                    </li>
                  );
                })}
              </ul>
            </span>
          </label>
        ))}
      </div>
    </Modal>
  );
}
