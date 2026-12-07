import type { ReactNode } from "react";
import { NAMES, SCREEN_DAYS, type Day, type Schedule } from "../../utils/registrations/schedules";
import { TimeInput, hhmm } from "./shared";

type TimeBox = (d: Day, c: string, off?: boolean) => ReactNode;
type ChangeDay = (i: number, p: Partial<Day>) => void;

/** tabela dos dias da semana (tipo, marcações, virada, jornada e horas descontadas) e legendas */
export function DaysTable({
  h,
  workdays,
  time,
  switchDayType,
  changeDay,
  copyDay,
}: {
  h: Schedule;
  workdays: Array<number | null | undefined>;
  time: TimeBox;
  switchDayType: (i: number, v: string) => void;
  changeDay: ChangeDay;
  copyDay: (i: number) => void;
}) {
  return (
    <>
      <div style={{ overflowX: "auto" }}>
        <table className="hor-grid">
          <thead>
            <tr>
              <th>Dia</th>
              <th>Tipo</th>
              <th>Entrada 01</th>
              <th>Saída 01</th>
              <th>Entrada 02</th>
              <th>Saída 02</th>
              <th>H. Virada</th>
              <th>Jornada</th>
              <th>H. Desc.</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {SCREEN_DAYS.map((i) => {
              const d = h.days.find((x) => x.index === i);
              if (!d) return null;
              const j = workdays[h.days.indexOf(d)];
              return (
                <tr key={i} className={d.type !== "workday" ? "inativo" : undefined}>
                  <td className="dia">{NAMES[i]}</td>
                  <td>
                    <select value={d.type} onChange={(e) => switchDayType(i, e.target.value)}>
                      <option value="workday">Jornada</option>
                      <option value="weeklyRest">DSR</option>
                      <option value="compensated">Compensado</option>
                      <option value="free">Dia livre</option>
                    </select>
                  </td>
                  <td className="tempo">{time(d, "start")}</td>
                  <td className="tempo">{time(d, "mealStart")}</td>
                  <td className="tempo">{time(d, "mealEnd")}</td>
                  <td className="tempo">{time(d, "end")}</td>
                  <td>{time(d, "dayRollover")}</td>
                  <td className="calc">
                    {j === undefined ? (
                      "—"
                    ) : j === null ? (
                      <span
                        style={{ color: "var(--red-fg)" }}
                        title="Confira a ordem dos horários ou o dia (1/2/3)"
                      >
                        verificar
                      </span>
                    ) : (
                      hhmm(j)
                    )}
                  </td>
                  <td className="tempo">
                    <div className="tempo-box">
                      <TimeInput
                        value={String(d.deductedHours ?? "")}
                        onChange={(v) => changeDay(i, { deductedHours: v })}
                        title="Horas descontadas em caso de falta (em branco = igual à jornada)"
                      />
                    </div>
                  </td>
                  <td style={{ whiteSpace: "nowrap" }}>
                    <button
                      className="icone"
                      title="Copiar este dia para outros dias"
                      aria-label="Copiar este dia para outros dias"
                      onClick={() => copyDay(i)}
                    >
                      <i className="ti ti-copy" />
                    </button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      <div className="legenda">
        <span>
          <button type="button" className="dia-n" tabIndex={-1} aria-hidden>
            1
          </button>{" "}
          mesmo dia
        </span>
        <span>
          <button type="button" className="dia-n d2" tabIndex={-1} aria-hidden>
            2
          </button>{" "}
          dia seguinte
        </span>
        <span>
          <button type="button" className="dia-n d3" tabIndex={-1} aria-hidden>
            3
          </button>{" "}
          dois dias depois
        </span>
        <span>
          • Clique no número para trocar. Use o <b>2</b> quando a jornada passar da meia-noite (ex.:
          entra 22:00 e sai 06:00 → saída no dia 2).
        </span>
      </div>
      <div className="legenda">
        <span>
          • <b>H. Virada</b>: hora em que o dia "vira" para as batidas. Batidas antes dela pertencem
          ao dia anterior. Padrão 23:59; em turnos noturnos use algo como 12:00 no dia 2.
        </span>
      </div>
      <div className="legenda">
        <span>
          • Cada dia pode ser Jornada, <b>DSR</b>, <b>Compensado</b> ou Dia livre, em qualquer
          combinação (5x2 com sábado e domingo de DSR, 4x3, dois dias compensados...). Folga que não
          é DSR fica como Dia livre.
        </span>
      </div>
    </>
  );
}

/** tabela da refeição flexível de cada dia */
export function FlexibleMealTable({
  h,
  time,
  changeDay,
}: {
  h: Schedule;
  time: TimeBox;
  changeDay: ChangeDay;
}) {
  return (
    <div style={{ overflowX: "auto" }}>
      <table className="hor-grid flex-grid">
        <thead>
          <tr>
            <th>Dia</th>
            <th>Usa flexível</th>
            <th>Pode sair a partir de</th>
            <th>Tem que voltar até</th>
          </tr>
        </thead>
        <tbody>
          {SCREEN_DAYS.map((i) => {
            const d = h.days.find((x) => x.index === i);
            if (!d) return null;
            const off = d.type !== "workday" || !d.flexible;
            return (
              <tr key={i} className={d.type !== "workday" ? "inativo" : undefined}>
                <td className="dia">{NAMES[i]}</td>
                <td style={{ textAlign: "center" }}>
                  <input
                    type="checkbox"
                    checked={!!d.flexible}
                    disabled={d.type !== "workday"}
                    onChange={(e) => changeDay(i, { flexible: e.target.checked })}
                    aria-label={`Usa flexível ${NAMES[i]}`}
                  />
                </td>
                <td className="tempo">{time(d, "flexibleStart", off)}</td>
                <td className="tempo">{time(d, "flexibleEnd", off)}</td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
