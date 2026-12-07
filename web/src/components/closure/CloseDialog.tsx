/* Janela "Fechar período" de uma empresa */
import { useState } from "react";
import { Notice } from "../common/Notice";
import { Modal } from "../common/Modal";
import { formatDateBr, errorText } from "../../utils/format";
import { settleMode } from "../../utils/closure/rules";
import { PeriodFields, Settle } from "./PeriodParts";
import { usePublish } from "./usePublish";
import { dialogBody, type Company, type HourBank } from "./types";

export function CloseDialog({
  e,
  hourBank,
  onSend,
  onClose,
}: {
  e: Company;
  hourBank: HourBank | null;
  onSend: (body: Record<string, unknown>) => Promise<void>;
  onClose: () => void;
}) {
  const [start, setStart] = useState(e.start);
  const [end, setEnd] = useState(e.end);
  const [pos, setPos] = useState(false);
  const [neg, setNeg] = useState(false);
  const [confirmData, setConfirmData] = useState(false);
  const [confirmed, setConfirmed] = useState(false);
  const [error, setError] = useState("");
  const [sending, setSending] = useState(false);
  const pub = usePublish();
  const skips = !!start && start > e.start;
  async function ok() {
    if (!start || !end || start > end)
      return setError("Confira as datas do período (a inicial não pode ser maior que a final).");
    if (skips && !confirmed) return setError("Marque que entendeu os dias sem cálculo.");
    if (!confirmData) return setError("Marque a confirmação para fechar.");
    setSending(true);
    try {
      const publish = await pub.read();
      await onSend({
        companyId: e.id,
        periodStart: e.start,
        periodEnd: e.end,
        start,
        end,
        confirmSkip: skips,
        settle: hourBank ? settleMode(pos, neg) : null,
        publish,
      });
    } catch (err) {
      setError(errorText(err));
    } finally {
      setSending(false);
    }
  }
  return (
    <Modal
      title="Fechar período"
      isOpen
      onClose={onClose}
      width={640}
      footer={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button className="btn primary" onClick={ok} disabled={sending}>
            {sending ? "Enviando…" : "Fechar período"}
          </button>
        </>
      }
    >
      <div style={dialogBody}>
        Fechar <b>{e.name}</b>. Período aberto:{" "}
        <b>
          {formatDateBr(e.start)} a {formatDateBr(e.end)}
        </b>{" "}
        — pode escolher outras datas:
        <br />
        <PeriodFields
          startOpen={e.start}
          start={start}
          end={end}
          onStart={setStart}
          onEnd={setEnd}
        />
        {skips ? (
          <label className="ck">
            <input
              type="checkbox"
              checked={confirmed}
              onChange={(x) => setConfirmed(x.target.checked)}
            />{" "}
            Entendi: os dias antes de {formatDateBr(start)} ficam sem cálculo e sem fechamento
          </label>
        ) : null}
        <br />• Fecha o banco de horas e o resumo de {e.activeEmployees} colaborador(es) (com as
        regras originais).
        <br />
        • O próximo período começa no dia seguinte à data final escolhida (não existe fechamento sem
        troca de período).
        <br />
        • Se precisar mexer no período fechado depois, use "Abrir período anterior" e feche de novo.
        <br />
        <br />
        {hourBank ? (
          <Settle
            pos={pos}
            neg={neg}
            onPos={setPos}
            onNeg={setNeg}
            totals={hourBank.totals}
            noParameter={hourBank.withoutParameter ?? undefined}
          />
        ) : (
          <div className="fp-bh">
            <small>
              Nenhum colaborador com saldo de banco de horas neste período: nada a quitar.
            </small>
          </div>
        )}
        <br />
        {pub.block}
        <br />
        <label className="ck">
          <input
            type="checkbox"
            checked={confirmData}
            onChange={(x) => setConfirmData(x.target.checked)}
          />{" "}
          Conferi o tratamento de ponto e quero fechar
        </label>
        <Notice text={error} />
      </div>
    </Modal>
  );
}
