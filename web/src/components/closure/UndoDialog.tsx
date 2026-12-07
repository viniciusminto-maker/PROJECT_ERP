/* ---------- desfazer a quitação automática de um mês (lançamentos manuais ficam) ---------- */
import { useState } from "react";
import { closureService } from "../../service/closure";
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { Modal } from "../common/Modal";
import { errorText } from "../../utils/format";
import { monthBr as toMonthBr } from "../../utils/closure/companies";
import { IconNotice } from "./IconNotice";
import { dialogBody, type AlertMsg, type Company } from "./types";

export function UndoDialog({
  e,
  onClose,
  onAlert,
}: {
  e: Company;
  onClose: () => void;
  onAlert: (a: AlertMsg) => void;
}) {
  const [month, setMonth] = useState(e.previous.end.slice(0, 7));
  const [simulated, setSimulated] = useState<{ n: number; employees: number } | null>(null);
  const [error, setError] = useState("");
  const monthBr = toMonthBr(month);
  async function view() {
    if (!/^\d{4}-\d{2}$/.test(month)) return setError("Escolha o mês.");
    try {
      const r = await closureService.undoSettlement(e.id, month + "-15", true);
      const s = { n: r.postings ?? 0, employees: r.employees ?? 0 };
      if (!s.n) {
        onClose();
        return onAlert({
          title: "Nada a desfazer",
          text: `Não há quitação automática de ${monthBr} em ${e.name}.`,
        });
      }
      setSimulated(s);
    } catch (err) {
      setError(errorText(err));
    }
  }
  async function undo() {
    try {
      const j = await closureService.undoSettlement(e.id, month + "-15", false);
      onClose();
      onAlert({ title: "Quitação desfeita", text: j.message ?? "" });
    } catch (err) {
      setError(errorText(err));
    }
  }
  return (
    <Modal
      title="Desfazer quitação do banco de horas"
      isOpen
      onClose={onClose}
      width={640}
      footer={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          {simulated ? (
            <button className="btn perigo" onClick={undo}>
              Desfazer quitação
            </button>
          ) : (
            <button className="btn primary" onClick={view}>
              Ver quantos
            </button>
          )}
        </>
      }
    >
      <div style={dialogBody}>
        Tira de <b>{e.name}</b> os pagamentos/descontos que a <b>quitação</b> lançou no mês
        escolhido. Os lançamentos manuais do tratamento não são mexidos.
        <br />
        <br />
        <div className="fgrid">
          <Field label="Mês">
            <input
              type="month"
              value={month}
              onChange={(x) => {
                setMonth(x.target.value);
                setSimulated(null);
              }}
            />
          </Field>
        </div>
        <IconNotice style={{ marginTop: 10 }}>
          Depois, feche esse período de novo para o resumo e a folha refletirem (use "Abrir período
          anterior").
        </IconNotice>
        {simulated ? (
          <p style={{ margin: 0 }}>
            Remover <b>{simulated.n}</b> lançamento(s) de quitação de <b>{simulated.employees}</b>{" "}
            colaborador(es) em {monthBr}?
          </p>
        ) : null}
        <Notice text={error} />
      </div>
    </Modal>
  );
}
