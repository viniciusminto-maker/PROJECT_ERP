/* mini calendário do sobreaviso: várias datas marcadas */
import { useState } from "react";
import { iso, MONTHS, monthCells, monthStart } from "../../utils/timesheet/calendar";
import { toggled } from "../../utils/timesheet/grid";

export function MiniCalendar({
  chosen,
  onChange,
  initial,
}: {
  chosen: Set<string>;
  onChange: (s: Set<string>) => void;
  initial: string;
}) {
  const [month, setMonth] = useState(() => monthStart(initial));
  const [today] = useState(() => iso(new Date()));
  const cells = monthCells(month);
  const advance = (n: number) => setMonth(new Date(month.getFullYear(), month.getMonth() + n, 1));
  return (
    <div className="mini-cal">
      <div className="mc-topo">
        <button type="button" onClick={() => advance(-1)} title="Mês anterior">
          <i className="ti ti-chevron-left" />
        </button>
        <b>
          {MONTHS[month.getMonth()]} {month.getFullYear()}
        </b>
        <button type="button" onClick={() => advance(1)} title="Próximo mês">
          <i className="ti ti-chevron-right" />
        </button>
      </div>
      <div className="mc-sem">
        {["S", "T", "Q", "Q", "S", "S", "D"].map((x, i) => (
          <span key={i}>{x}</span>
        ))}
      </div>
      <div className="mc-grade">
        {cells.map((d) => {
          const k = iso(d);
          return (
            <button
              type="button"
              key={k}
              className={
                "mc-dia" +
                (d.getMonth() !== month.getMonth() ? " fora" : "") +
                (chosen.has(k) ? " sel" : "") +
                (k === today ? " hoje" : "")
              }
              onClick={() => onChange(toggled(chosen, k))}
            >
              {d.getDate()}
            </button>
          );
        })}
      </div>
      <div className="mc-rodape">
        <span>{chosen.size} data(s)</span>
        <button type="button" disabled={!chosen.size} onClick={() => onChange(new Set())}>
          Limpar
        </button>
      </div>
    </div>
  );
}
