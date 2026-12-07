/* Aulas do professor › mini calendário do mês (número = aulas no dia; clique marca o dia) */
import { iso, monthGrid } from "../../utils/persons/extras";

const MONTHS = [
  "janeiro",
  "fevereiro",
  "março",
  "abril",
  "maio",
  "junho",
  "julho",
  "agosto",
  "setembro",
  "outubro",
  "novembro",
  "dezembro",
];

export function LessonsCalendar({
  month,
  setMonth,
  today,
  account,
  selected,
  setSelected,
  viewing,
  onDay,
}: {
  month: Date;
  setMonth: (d: Date) => void;
  today: string;
  account: Record<string, number>;
  selected: Set<string>;
  setSelected: (s: Set<string>) => void;
  viewing: string | null;
  onDay: (k: string) => void;
}) {
  const { year, m, start, nDays } = monthGrid(month);
  return (
    <div className="mini-cal aulas-cal">
      <div className="mc-topo">
        <button
          type="button"
          aria-label="Mês anterior"
          onClick={() => setMonth(new Date(year, m - 1, 1))}
        >
          ‹
        </button>
        <b>
          {MONTHS[m]} {year}
        </b>
        <button
          type="button"
          aria-label="Próximo mês"
          onClick={() => setMonth(new Date(year, m + 1, 1))}
        >
          ›
        </button>
      </div>
      <div className="mc-sem">
        {["Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"].map((x) => (
          <span key={x}>{x}</span>
        ))}
      </div>
      <div className="mc-grade">
        {Array.from({ length: start }, (_, i) => (
          <span key={"v" + i} />
        ))}
        {Array.from({ length: nDays }, (_, i) => {
          const k = iso(new Date(year, m, i + 1)),
            q = account[k] ?? 0;
          return (
            <button
              key={k}
              type="button"
              className={
                "mc-dia" +
                (k === today ? " hoje" : "") +
                (q ? " tem" : "") +
                (selected.has(k) ? " sel" : "") +
                (viewing === k ? " ver" : "")
              }
              title={q ? q + " aula(s)" : "sem aula"}
              onClick={() => onDay(k)}
            >
              {i + 1}
              {q ? <i>{q}</i> : null}
            </button>
          );
        })}
      </div>
      <div className="mc-rodape">
        <span>
          {selected.size ? (
            selected.size + " dia(s) marcado(s)"
          ) : (
            <>
              <i className="ti ti-point-filled" /> número = aulas no dia
            </>
          )}
        </span>
        {selected.size ? (
          <button type="button" onClick={() => setSelected(new Set())}>
            Desmarcar
          </button>
        ) : null}
      </div>
    </div>
  );
}
