/* Cadastro de pessoa › bloco 3 (Jornada): horário e parâmetro, jornada (histórico), aulas do professor e tolerâncias */
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { Workday } from "./Sections";
import { TeacherLessons } from "./Extras";
import type { PersonState } from "./usePerson";
import type { PersonFormParts } from "./PersonFormParts";

/** cadastro novo: tipo de jornada (horário fixo ou escala) e a escala */
function PersonNewWorkday({ p, f }: { p: PersonState; f: PersonFormParts }) {
  const { newWorkday, setNewWorkday, tried, rosters } = p;
  const { caption } = f;
  return (
    <div className="fgrid">
      <Field label="Tipo de jornada">
        <select
          value={newWorkday.type}
          onChange={(e) => setNewWorkday({ ...newWorkday, type: e.target.value })}
        >
          <option value="H">Horário fixo (semanal)</option>
          <option value="E">Escala (12x36, 6x1, revezamento...)</option>
        </select>
      </Field>
      {newWorkday.type === "E" ? (
        <Field
          label={caption("Escala", true)}
          className={"obrig" + (tried && !newWorkday.rosterId ? " campo-erro" : "")}
        >
          <select
            required
            value={newWorkday.rosterId}
            onChange={(e) => setNewWorkday({ ...newWorkday, rosterId: e.target.value })}
          >
            <option value="">
              {rosters.length
                ? "— escolha a escala —"
                : "Nenhuma escala cadastrada (cadastre no painel atual)"}
            </option>
            {rosters.map((x) => (
              <option key={x.id} value={String(x.id)}>
                {x.code} – {x.description}
              </option>
            ))}
          </select>
        </Field>
      ) : null}
      {newWorkday.type === "E" ? (
        <div className="f full">
          <small style={{ color: "var(--text-muted-fg)" }}>
            Com escala, o campo Horário acima é usado só como referência; o cálculo segue a escala
            dia a dia, desde a admissão.
          </small>
        </div>
      ) : null}
    </div>
  );
}

export function PersonBlockWorkday({ p, f }: { p: PersonState; f: PersonFormParts }) {
  const { pk, teacher, record, original, lookups, rosters, workdayVersion, toWorkday } = p;
  const { table, toleranceButtons, entry, marker } = f;
  return (
    <>
      <section className="fs" data-cf-regras="1" style={{ order: 0 }}>
        <h4>
          <i className="ti ti-clock-hour-4" /> Horário e parâmetro
        </h4>
        <div className="fgrid">
          {teacher ? null : table("scheduleCode", "schedules", "Horário", true)}
          {table("parameterCode", "parameters", "Parâmetros", true)}
          {table("calendarCode", "calendars", "Calendário", false)}
          {table("locationCode", "locations", "Localização", false)}
        </div>
        {pk && record.scheduleCode !== original.scheduleCode ? (
          <Notice
            type="info"
            text="Trocar o horário aqui vale a partir de hoje. Para outra data, inclua uma vigência na seção Jornada."
          />
        ) : null}
      </section>
      <section
        className="fs"
        data-px="jornada"
        style={{ order: 1, ...(teacher ? { display: "none" } : {}) }}
      >
        <h4>
          <i className="ti ti-calendar-time" /> Jornada: horário ou escala (histórico)
        </h4>
        {pk ? (
          <Workday
            pk={pk}
            schedules={lookups.schedules ?? []}
            rosters={rosters}
            version={workdayVersion}
            onChanged={toWorkday}
          />
        ) : (
          <PersonNewWorkday p={p} f={f} />
        )}
      </section>
      {teacher ? (
        <section className="fs" data-px="aulas">
          <h4>
            <i className="ti ti-school" /> Aulas do professor
          </h4>
          {pk ? (
            <TeacherLessons pk={pk} />
          ) : (
            <small className="muted">
              <i className="ti ti-info-circle" /> Salve o cadastro primeiro; depois escolha as
              horas-aula e lance as aulas aqui mesmo.
            </small>
          )}
        </section>
      ) : null}
      <section className="fs" style={{ order: 2 }}>
        <h4>
          <i className="ti ti-adjustments" /> Tolerâncias
        </h4>
        <div className="fgrid">
          {table(
            "lateToleranceCode",
            "lateTolerances",
            "Tolerância de atrasos",
            true,
            toleranceButtons("lateToleranceCode", "late"),
          )}
          {table(
            "overtimeToleranceCode",
            "overtimeTolerances",
            "Tolerância de hora extra",
            true,
            toleranceButtons("overtimeToleranceCode", "overtime"),
          )}
          {entry(
            "monthlyHours",
            "Base mensal (horas)",
            { type: "number", step: "0.01", min: 1, inputMode: "decimal" },
            true,
          )}
          {marker("unhealthy", "Insalubridade")}
          {marker("hazardous", "Periculosidade")}
        </div>
      </section>
    </>
  );
}
