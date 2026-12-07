/* Editor completo de Parâmetros › abas "Eventos" e "Mensal" */
import { Field } from "../common/Field";
import { SCREEN_EVENTS, fieldText, type Param } from "../../utils/registrations/parameters";
import { RegistrationNotice, TimeInput, Req, EventSelect } from "./shared";
import type { ParameterEditorState } from "./useParameterEditor";

export function ParameterEventsTab({ editor, p }: { editor: ParameterEditorState; p: Param }) {
  const { errors, events, refresh } = editor;
  return (
    <>
      <RegistrationNotice info>
        Escolha qual evento recebe cada tipo de hora apurada. Os marcados com{" "}
        <b style={{ color: "var(--red-fg)" }}>*</b> são obrigatórios.
      </RegistrationNotice>
      <div className="ev-lista">
        {SCREEN_EVENTS.map(([k, caption, required]) => (
          <Field key={k} label={required ? <Req t={caption} /> : caption}>
            <EventSelect
              value={p.events[k]?.eventId}
              onChange={(v) =>
                refresh((x) => ({
                  ...x,
                  events: { ...x.events, [k]: v ? { eventId: v } : null },
                }))
              }
              events={events}
              field={"events." + k}
              error={errors.tem("events." + k)}
            />
          </Field>
        ))}
      </div>
    </>
  );
}

export function ParameterMonthlyTab({ editor, p }: { editor: ParameterEditorState; p: Param }) {
  const { setMonthly } = editor;
  const m = p.monthly;
  return (
    <div className="cad-grid">
      <Field label="Férias" className="c4">
        <select
          value={fieldText(m, "vacationType")}
          onChange={(e) => setMonthly("vacationType", e.target.value)}
        >
          <option value="M">Mensal</option>
          <option value="P">Período</option>
        </select>
      </Field>
      <Field label="Afastamento" className="c4">
        <select
          value={fieldText(m, "leaveType")}
          onChange={(e) => setMonthly("leaveType", e.target.value)}
        >
          <option value="M">Mensal</option>
          <option value="P">Período</option>
        </select>
      </Field>
      <Field label="Horas cascata" className="c4">
        <select
          value={fieldText(m, "cascadeType")}
          onChange={(e) => setMonthly("cascadeType", e.target.value)}
        >
          <option value="M">Mensal</option>
          <option value="S">Semanal</option>
        </select>
      </Field>
      <Field label="Cálculo de horista / estagiário" className="c4">
        <select
          value={fieldText(m, "hourlyCalculation")}
          onChange={(e) => setMonthly("hourlyCalculation", e.target.value)}
        >
          <option value="H">Horas base</option>
          <option value="A">Horas apontadas</option>
        </select>
      </Field>
      <Field label="DSR – tolerância de desconto (folga)" className="c4">
        <TimeInput
          value={fieldText(m, "weeklyRestDayOffTolerance")}
          onChange={(v) => setMonthly("weeklyRestDayOffTolerance", v)}
        />
      </Field>
      <Field label="DSR – tolerância de desconto (feriado)" className="c4">
        <TimeInput
          value={fieldText(m, "weeklyRestHolidayTolerance")}
          onChange={(v) => setMonthly("weeklyRestHolidayTolerance", v)}
        />
      </Field>
      <label className="ck c12">
        <input
          type="checkbox"
          checked={!!m.weeklyRestDiscountAll}
          onChange={(e) => setMonthly("weeklyRestDiscountAll", e.target.checked)}
        />{" "}
        <span>
          Horário com mais de um DSR na semana (ex.: escala 5x2): a falta acima da tolerância
          desconta <b>todos</b> os DSR da semana. Desmarcado, desconta um DSR por semana.
        </span>
      </label>
    </div>
  );
}
