import { formatDateBr } from "../../utils/format";
import { isMovable } from "../../utils/registrations/rules";
import { ddmm, type City, type Holiday } from "../../utils/registrations/calendars";

/** tabela de feriados do calendário (edição linha a linha) */
export function HolidaysTable({
  order,
  holidays,
  city,
  change,
  setHolidays,
  setDirty,
}: {
  order: Array<{ f: Holiday; i: number }>;
  holidays: Holiday[];
  city: City | null;
  change: (i: number, p: Partial<Holiday>) => void;
  setHolidays: (l: Holiday[]) => void;
  setDirty: (v: boolean) => void;
}) {
  return (
    <div className="rolagem">
      <table className="px-hist cal-tab">
        <thead>
          <tr>
            <th>Data</th>
            <th>Repete todo ano</th>
            <th>Descrição (até 21 letras)</th>
            <th>Origem</th>
            <th title="Guardar na base de feriados da cidade para as próximas empresas">
              Base da cidade
            </th>
            <th />
          </tr>
        </thead>
        <tbody>
          {order.map(({ f, i }) => {
            const isMovableHoliday = isMovable(f.description);
            return (
              <tr key={i} className={f.isNew ? "novo" : undefined}>
                <td>
                  <input
                    type="date"
                    value={f.date}
                    aria-label="Data"
                    onChange={(e) => change(i, { date: e.target.value })}
                  />{" "}
                  <small>
                    {f.date
                      ? f.repeatsYearly
                        ? ddmm(f.date) + " todo ano"
                        : formatDateBr(f.date)
                      : ""}
                  </small>
                </td>
                <td style={{ textAlign: "center" }}>
                  <input
                    type="checkbox"
                    checked={f.repeatsYearly}
                    aria-label="Repete todo ano"
                    disabled={isMovableHoliday}
                    title={isMovableHoliday ? "Feriado móvel: a data muda a cada ano" : undefined}
                    onChange={(e) => change(i, { repeatsYearly: e.target.checked })}
                  />
                </td>
                <td>
                  <input
                    data-k="descricao"
                    maxLength={21}
                    value={f.description}
                    aria-label="Descrição"
                    style={{ width: 220 }}
                    onChange={(e) => change(i, { description: e.target.value })}
                  />
                  {isMovableHoliday ? (
                    <>
                      {" "}
                      <span className="tag laranja" title="Muda de data a cada ano">
                        móvel
                      </span>
                    </>
                  ) : null}
                </td>
                <td>
                  <small>{f.source || (f.isNew ? "manual" : "cadastrado")}</small>
                </td>
                <td style={{ textAlign: "center" }}>
                  <input
                    type="checkbox"
                    checked={!!f.municipal}
                    aria-label="Base da cidade"
                    disabled={!(f.repeatsYearly && city)}
                    title={
                      city
                        ? "Guardar como feriado municipal de " + city.name
                        : "Escolha a cidade para usar"
                    }
                    onChange={(e) => change(i, { municipal: e.target.checked })}
                  />
                </td>
                <td style={{ textAlign: "right" }}>
                  <button
                    type="button"
                    className="btn ghost mini"
                    title="Remover"
                    aria-label="Remover"
                    onClick={() => {
                      setHolidays(holidays.filter((_, k) => k !== i));
                      setDirty(true);
                    }}
                  >
                    <i className="ti ti-trash" />
                  </button>
                </td>
              </tr>
            );
          })}
          {!holidays.length ? (
            <tr>
              <td colSpan={6} style={{ color: "var(--text-muted-fg)" }}>
                Nenhum feriado. Escolha a cidade e clique em "Buscar feriados da cidade".
              </td>
            </tr>
          ) : null}
        </tbody>
      </table>
    </div>
  );
}
