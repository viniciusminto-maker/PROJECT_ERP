/* Janela "Banco de horas" de uma empresa (saldos no fim do período) */
import { Link } from "react-router";
import { Modal } from "../common/Modal";
import { formatDateBr } from "../../utils/format";
import { dialogBody, type HourBank } from "./types";

export function HourBankDialog({
  hourBank: bh,
  onClose,
  onGoToClose,
}: {
  hourBank: HourBank;
  onClose: () => void;
  onGoToClose: () => void;
}) {
  return (
    <Modal
      title="Banco de horas"
      isOpen
      onClose={onClose}
      width={640}
      footer={
        <>
          <button className="btn ghost" onClick={onClose}>
            Fechar
          </button>
          <button className="btn primary" onClick={onGoToClose}>
            Ir para o fechamento
          </button>
        </>
      }
    >
      <div style={dialogBody}>
        <b>{bh.items.length}</b> colaborador(es) com saldo no fim do período{" "}
        {formatDateBr(bh.period.end)} ({bh.totals.positive} positivo(s), {bh.totals.negative}{" "}
        negativo(s)).
        <div
          style={{
            maxHeight: 260,
            overflow: "auto",
            border: "1px solid var(--border-bd)",
            borderRadius: 8,
            marginTop: 10,
          }}
        >
          <table style={{ width: "100%", borderCollapse: "collapse", fontSize: 12.5 }}>
            <tbody>
              {bh.items.map((x, i) => (
                <tr key={i} style={{ borderBottom: "1px solid var(--border-bd)" }}>
                  <td style={{ padding: "5px 8px" }}>{x.name}</td>
                  <td style={{ color: "var(--text-muted-fg)" }}>{x.department}</td>
                  <td
                    style={{
                      textAlign: "right",
                      paddingRight: 8,
                      fontWeight: 700,
                      color: x.minutes > 0 ? "var(--green)" : "var(--red)",
                    }}
                  >
                    {x.balance}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p style={{ fontSize: 12.5, color: "var(--text-muted-fg)", marginTop: 10, marginBottom: 0 }}>
          No <b>Fechar período</b> o saldo é <b>transferido</b> pelo parâmetro (segue como verba de
          banco; o que passar do limite vai para o evento excedente). Para <b>quitar</b>, marque
          "Quitar banco de horas" no fechamento. Ajustes parciais: <b>Lançamento manual</b> no{" "}
          <Link to="/timesheet">Tratamento de ponto</Link>.
        </p>
      </div>
    </Modal>
  );
}
