/* Janelas "Alterar período" e "Atenção: dias sem cálculo" */
import { useState } from "react";
import { Notice } from "../common/Notice";
import { Modal } from "../common/Modal";
import { formatDateBr, errorText } from "../../utils/format";
import { IconNotice } from "./IconNotice";
import { PeriodFields } from "./PeriodParts";
import { dialogBody, type Company } from "./types";

export function PeriodDialog({
  e,
  onSend,
  onClose,
}: {
  e: Company;
  onSend: (start: string, end: string) => Promise<void>;
  onClose: () => void;
}) {
  const [start, setStart] = useState(e.start);
  const [end, setEnd] = useState(e.end);
  const [error, setError] = useState("");
  async function ok() {
    if (!start || !end || start > end)
      return setError("Confira as datas (a inicial não pode ser maior que a final).");
    try {
      await onSend(start, end);
    } catch (err) {
      setError(errorText(err));
    }
  }
  return (
    <Modal
      title="Alterar período"
      isOpen
      onClose={onClose}
      width={640}
      footer={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button className="btn primary" onClick={ok}>
            Alterar período
          </button>
        </>
      }
    >
      <div style={dialogBody}>
        Período aberto de <b>{e.name}</b>:{" "}
        <b>
          {formatDateBr(e.start)} a {formatDateBr(e.end)}
        </b>
        . Escolha as novas datas:
        <br />
        <PeriodFields
          startOpen={e.start}
          start={start}
          end={end}
          onStart={setStart}
          onEnd={setEnd}
        />
        <Notice text={error} />
      </div>
    </Modal>
  );
}

export function SkipDialog({
  p,
  onContinue,
  onClose,
}: {
  p: { text: string; from: string; to: string; days: number; action: string };
  onContinue: () => void;
  onClose: () => void;
}) {
  const [confirmed, setConfirmed] = useState(false);
  return (
    <Modal
      title="Atenção: dias sem cálculo"
      isOpen
      onClose={onClose}
      width={640}
      footer={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button className="btn perigo" disabled={!confirmed} onClick={onContinue}>
            Continuar
          </button>
        </>
      }
    >
      <div style={dialogBody}>
        <IconNotice>{p.text}</IconNotice>
        Os dias{" "}
        <b>
          {formatDateBr(p.from)} a {formatDateBr(p.to)}
        </b>{" "}
        ({p.days} dia(s)) não serão calculados nem fechados.
        <br />
        <br />
        <label className="ck">
          <input
            type="checkbox"
            checked={confirmed}
            onChange={(e) => setConfirmed(e.target.checked)}
          />{" "}
          Entendi e quero {p.action} mesmo assim
        </label>
      </div>
    </Modal>
  );
}
