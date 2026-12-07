import type { Dispatch, SetStateAction } from "react";
import { formatDateBr, errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { RegistrationDialog } from "./shared";
import { ddmm, type City, type Holiday } from "../../utils/registrations/calendars";
import { recalculateCalendar } from "../../service/registrations";

type Suggestion = Holiday & { checked: boolean };
type Recalc = { calendarId: number; dates: string[]; employeeIds: number[] };

/** feriados encontrados para a cidade: aprova dia por dia */
export function SuggestionsDialog({
  suggestions,
  setSuggestions,
  city,
  holidays,
  setHolidays,
  setDirty,
}: {
  suggestions: Suggestion[];
  setSuggestions: Dispatch<SetStateAction<Suggestion[] | null>>;
  city: City | null;
  holidays: Holiday[];
  setHolidays: (l: Holiday[]) => void;
  setDirty: (v: boolean) => void;
}) {
  const toast = useToast();
  return (
    <RegistrationDialog
      title={`Feriados encontrados${city ? ` — ${city.name} (${city.state})` : ""}`}
      icon="ti-calendar-search"
      width={640}
      onClose={() => setSuggestions(null)}
      buttons={
        <>
          <button className="btn ghost" onClick={() => setSuggestions(null)}>
            Cancelar
          </button>
          <button
            className="btn primary"
            onClick={() => {
              const ok = suggestions.filter((x) => x.checked);
              setHolidays([
                ...holidays,
                ...ok.map((x) => ({
                  date: x.date,
                  repeatsYearly: x.repeatsYearly,
                  description: x.description,
                  source: x.source,
                  municipal: /Municipal/.test(x.source ?? ""),
                })),
              ]);
              if (ok.length) setDirty(true);
              setSuggestions(null);
              toast(
                ok.length
                  ? `${ok.length} feriado(s) aprovado(s). Confira e salve o calendário.`
                  : "Nenhum feriado aprovado.",
              );
            }}
          >
            <i className="ti ti-check" /> Aprovar marcados
          </button>
        </>
      }
    >
      <p style={{ margin: "0 0 8px", fontSize: 13 }}>
        Marque os dias que vão para o calendário. Nada é gravado até você salvar o calendário.
      </p>
      <label className="ck" style={{ marginBottom: 6 }}>
        <input
          type="checkbox"
          data-todos
          checked={suggestions.every((x) => x.checked)}
          onChange={(e) =>
            setSuggestions((l) => l?.map((x) => ({ ...x, checked: e.target.checked })) ?? null)
          }
        />{" "}
        Marcar / desmarcar todos
      </label>
      <div style={{ maxHeight: "52vh", overflow: "auto" }}>
        <table className="px-hist cal-tab">
          <thead>
            <tr>
              <th />
              <th>Data</th>
              <th>Feriado</th>
              <th>Origem</th>
            </tr>
          </thead>
          <tbody>
            {suggestions.map((x, k) => (
              <tr key={k}>
                <td>
                  <input
                    type="checkbox"
                    checked={x.checked}
                    aria-label={x.description}
                    onChange={(e) =>
                      setSuggestions(
                        (l) =>
                          l?.map((y, j) => (j === k ? { ...y, checked: e.target.checked } : y)) ??
                          null,
                      )
                    }
                  />
                </td>
                <td style={{ whiteSpace: "nowrap" }}>
                  {x.repeatsYearly ? ddmm(x.date) + " (todo ano)" : formatDateBr(x.date)}
                </td>
                <td>{x.description}</td>
                <td>
                  <small>{x.source}</small>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </RegistrationDialog>
  );
}

/** feriado mudou em dia que já passou: oferece recalcular quem usa o calendário */
export function RecalcDialog({
  recalc,
  setRecalc,
  onSaved,
}: {
  recalc: Recalc;
  setRecalc: (r: Recalc | null) => void;
  onSaved: (id: number) => void;
}) {
  const toast = useToast();
  return (
    <RegistrationDialog
      title="Feriado em data que já passou"
      icon="ti-calendar-event"
      width={520}
      onClose={() => {
        const c = recalc.calendarId;
        setRecalc(null);
        toast("Sem recálculo: os dias antigos continuam com o cálculo de antes.", "erro");
        onSaved(c);
      }}
      buttons={
        <>
          <button
            className="btn ghost"
            onClick={() => {
              const c = recalc.calendarId;
              setRecalc(null);
              toast("Sem recálculo: os dias antigos continuam com o cálculo de antes.", "erro");
              onSaved(c);
            }}
          >
            Não recalcular
          </button>
          <button
            className="btn primary"
            onClick={async () => {
              const r = recalc;
              setRecalc(null);
              try {
                await recalculateCalendar({
                  dates: r.dates,
                  employeeIds: r.employeeIds,
                  calendarId: r.calendarId,
                });
                toast(`Recalculando ${r.employeeIds.length} colaborador(es)…`);
              } catch (e) {
                toast(errorText(e), "erro");
              }
              onSaved(r.calendarId);
            }}
          >
            <i className="ti ti-refresh" /> Recalcular para todos ({recalc.employeeIds.length})
          </button>
        </>
      }
    >
      <p>
        O feriado mudou em dia(s) que já passaram:{" "}
        <b>{recalc.dates.map(formatDateBr).join(", ")}</b>. Para os cálculos refletirem, é preciso
        recalcular esses dias. <b>{recalc.employeeIds.length}</b> colaborador(es) usam este
        calendário.
      </p>
    </RegistrationDialog>
  );
}
