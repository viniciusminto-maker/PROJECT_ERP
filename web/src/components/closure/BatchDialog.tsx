/* Janela "Fechar N empresa(s) ao mesmo tempo" */
import { useState } from "react";
import { Notice } from "../common/Notice";
import { Modal } from "../common/Modal";
import { formatDateBr, errorText } from "../../utils/format";
import { settleMode } from "../../utils/closure/rules";
import { companyName, sumHourBankTotals } from "../../utils/closure/companies";
import { IconNotice } from "./IconNotice";
import { Settle } from "./PeriodParts";
import { usePublish } from "./usePublish";
import { dialogBody, type Company, type HourBank, type Publish } from "./types";

function BatchTable({ list, todayValue }: { list: Company[]; todayValue: string }) {
  return (
    <div
      style={{
        maxHeight: 230,
        overflow: "auto",
        border: "1px solid var(--border-bd)",
        borderRadius: 8,
        marginBottom: 10,
      }}
    >
      <table style={{ width: "100%", borderCollapse: "collapse", fontSize: 13 }}>
        <tbody>
          {list.map((e) => (
            <tr key={e.id} style={{ borderBottom: "1px solid var(--border-bd)" }}>
              <td style={{ padding: "7px 10px" }}>
                <b>{companyName(e)}</b>
                <br />
                <small style={{ color: "var(--text-muted-fg)" }}>
                  {e.activeEmployees} colaborador(es)
                </small>
              </td>
              <td style={{ padding: "7px 10px", whiteSpace: "nowrap" }}>
                {formatDateBr(e.start)} a {formatDateBr(e.end)}
                {e.end > todayValue ? (
                  <>
                    {" "}
                    <span className="tag laranja">ainda não terminou</span>
                  </>
                ) : null}
              </td>
              <td
                style={{
                  padding: "7px 10px",
                  whiteSpace: "nowrap",
                  color: "var(--text-muted-fg)",
                }}
              >
                → {formatDateBr(e.next.start)} a {formatDateBr(e.next.end)}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function BatchDialog({
  list,
  hourBanks,
  today,
  onSend,
  onClose,
}: {
  list: Company[];
  hourBanks: Array<HourBank | null>;
  today?: string;
  onSend: (settle: ReturnType<typeof settleMode>, publish: Publish | null) => Promise<void>;
  onClose: () => void;
}) {
  const [pos, setPos] = useState(false);
  const [neg, setNeg] = useState(false);
  const [confirmData, setConfirmData] = useState(false);
  const [error, setError] = useState("");
  const pub = usePublish();
  const [todayValue] = useState(() => today ?? new Date().toISOString().slice(0, 10));
  const withHourBank = hourBanks.filter((x): x is HourBank => !!x);
  const tot = sumHourBankTotals(withHourBank);
  const advanced = list.filter((e) => e.end > todayValue).length;
  async function ok() {
    if (!confirmData) return setError("Marque a confirmação para fechar.");
    try {
      await onSend(settleMode(pos, neg), await pub.read());
    } catch (err) {
      setError(errorText(err));
    }
  }
  return (
    <Modal
      title={`Fechar ${list.length} empresa(s) ao mesmo tempo`}
      isOpen
      onClose={onClose}
      width={640}
      footer={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button className="btn primary" onClick={ok}>
            Fechar {list.length} empresa(s)
          </button>
        </>
      }
    >
      <div style={dialogBody}>
        <BatchTable list={list} todayValue={todayValue} />• Cada empresa fecha o{" "}
        <b>seu período aberto</b> (para escolher outras datas, feche a empresa pelo cartão dela).
        <br />
        • Fecha banco de horas e resumo de todos os colaboradores e troca o período de cada empresa.
        <br />
        <br />
        {advanced ? (
          <>
            <IconNotice>
              {advanced} empresa(s) com período que <b>ainda não terminou</b>: os dias depois de
              hoje fecham sem batidas.
            </IconNotice>
            <br />
          </>
        ) : null}
        {withHourBank.length ? (
          <Settle pos={pos} neg={neg} onPos={setPos} onNeg={setNeg} totals={tot} />
        ) : (
          <div className="fp-bh">
            <small>Nenhum colaborador com saldo de banco de horas: nada a quitar.</small>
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
          Conferi o tratamento de ponto de todas e quero fechar
        </label>
        <Notice text={error} />
      </div>
    </Modal>
  );
}
