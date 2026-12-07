/* linha de detalhe de um dia (batidas, eventos e dados do dia) */
import { PUNCH_ORIGIN } from "../../constants/timesheet";
import type { Day } from "../../model/timesheet";

export function DayDetail({ d, nCols }: { d: Day; nCols: number }) {
  return (
    <tr className="tr-detalhe">
      <td colSpan={nCols}>
        <div className="grupo">
          <h5>Batidas</h5>
          <ul>
            {d.punches.length ? (
              d.punches.map((m, i) =>
                // prettier-ignore
                <li key={i}>
                  {m.type === "F" ? "F.M." : m.time}
                  {m.dayOffset
                    ? m.dayOffset > 0
                      ? " (dia seguinte)"
                      : " (dia anterior)"
                    : ""}{" "}
                  —{" "}
                  {m.type === "O" ? "relógio " + (m.clock ?? "") : PUNCH_ORIGIN[m.type]}
                </li>,
              )
            ) : (
              <li>Nenhuma</li>
            )}
          </ul>
        </div>
        <div className="grupo">
          <h5>Eventos do dia</h5>
          <ul>
            {d.dayEvents.length ? (
              d.dayEvents.map((e, i) => (
                <li key={i}>
                  {e.code} – {e.description}: <b>{e.total}</b>
                  {e.source === "allowance" ? (
                    <small> (abono)</small>
                  ) : e.source === "posting" ? (
                    <small> (lançamento)</small>
                  ) : null}
                </li>
              ))
            ) : (
              <li>Nenhum</li>
            )}
          </ul>
        </div>
        <div className="grupo">
          <h5>Dia</h5>
          <ul>
            <li>Atividade: {d.activityName ?? "—"}</li>
            <li>
              Horário: {d.schedule ?? "—"} ({d.workday})
            </li>
            <li>Parâmetro: {d.parameter ?? "—"}</li>
            {d.allowance ? (
              <li>
                Abono: <b>{d.allowance.total}</b> {d.allowance.reason ?? ""}
              </li>
            ) : null}
          </ul>
        </div>
      </td>
    </tr>
  );
}
