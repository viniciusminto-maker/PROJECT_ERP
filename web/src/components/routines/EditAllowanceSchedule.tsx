/* Edição de uma programação de abono: dados, datas e colaboradores */
import type { CSSProperties, InputHTMLAttributes } from "react";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import { QuestionDialog } from "../timesheet/Dialogs";
import { companyName } from "../../utils/routines/format";
import { useEditAllowanceSchedule, type OnScheduleSaved } from "./useEditAllowanceSchedule";

type Editor = ReturnType<typeof useEditAllowanceSchedule>;

export function EditAllowanceSchedule({
  id,
  nextCodeValue,
  onClose,
  onSaved,
}: {
  id: number | null;
  nextCodeValue: number;
  onClose: () => void;
  onSaved: OnScheduleSaved;
}) {
  const s = useEditAllowanceSchedule(id, nextCodeValue, onSaved);
  const { op, p, setP, loaded, question, setQuestion, save, askDelete } = s;
  if (!loaded) return <div className="empty-state">Carregando…</div>;
  const ev = (op?.events ?? []).map((e) => (
    <option key={e.id} value={String(e.id)}>
      {e.code} – {e.description}
    </option>
  ));
  const field = (
    k: string,
    caption: string,
    props: InputHTMLAttributes<HTMLInputElement> = {},
    style?: CSSProperties,
  ) => (
    <Field label={caption} style={style}>
      <input value={p[k] ?? ""} onChange={(e) => setP({ ...p, [k]: e.target.value })} {...props} />
    </Field>
  );
  return (
    <>
      <PageHeader
        title={id ? `Programação ${p.code} – ${p.description}` : "Nova programação de abono"}
        text="O abono é aplicado pelo cálculo em cada data programada, para cada colaborador escolhido"
      >
        <button className="btn ghost" onClick={onClose}>
          <i className="ti ti-arrow-left" /> Lista
        </button>
        {id ? (
          <button className="btn ghost" onClick={askDelete}>
            <i className="ti ti-trash" /> Excluir
          </button>
        ) : null}
        <button className="btn primary" onClick={save}>
          <i className="ti ti-device-floppy" /> Salvar
        </button>
      </PageHeader>
      <div className="panel-card">
        <div className="fgrid">
          {field("code", "Código *", { type: "number", min: 1 })}
          {field(
            "description",
            "Descrição *",
            { maxLength: 100, placeholder: "Ex.: ACORDO SINDICAL" },
            { gridColumn: "span 2" },
          )}
          <Field label="Evento a abonar *">
            <select
              value={p.originEventId}
              onChange={(e) => setP({ ...p, originEventId: e.target.value })}
            >
              <option value="">— escolha —</option>
              {ev}
            </select>
          </Field>
          <Field label="Evento de abono (destino) *">
            <select
              value={p.destinationEventId}
              onChange={(e) => setP({ ...p, destinationEventId: e.target.value })}
            >
              <option value="">— escolha —</option>
              {ev}
            </select>
          </Field>
          <Field label="Justificativa">
            <select
              value={p.justificationId}
              onChange={(e) => setP({ ...p, justificationId: e.target.value })}
            >
              <option value="">—</option>
              {(op?.justifications ?? []).map((j) => (
                <option key={j.id} value={String(j.id)}>
                  {j.description}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Quanto abonar">
            <select value={p.type} onChange={(e) => setP({ ...p, type: e.target.value })}>
              <option value="T">Todo o evento do dia</option>
              <option value="P">Até uma quantidade de horas</option>
            </select>
          </Field>
          {p.type === "P" ? field("value", "Horas a abonar", { placeholder: "HH:MM" }) : null}
          {field("minimum", "Só se o evento tiver no mínimo", { placeholder: "HH:MM (vazio = 0)" })}
          {field("maximum", "e no máximo", { placeholder: "HH:MM (vazio = sem limite)" })}
        </div>
      </div>
      <div className="pa-col">
        <ScheduleDates s={s} />
        <SchedulePersons s={s} />
      </div>
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}

/** painel Datas: uma data, um intervalo (opcionalmente só dias úteis) e as datas escolhidas */
function ScheduleDates({ s }: { s: Editor }) {
  const { toast, dates, setDates, d1, setD1, interval, setInterval, today, sorted, addInterval } =
    s;
  return (
    <div className="panel-card">
      <h3>
        <i className="ti ti-calendar" /> Datas <small>({sorted.length})</small>
      </h3>
      <div className="fgrid">
        <Field label="Data">
          <input type="date" value={d1} onChange={(e) => setD1(e.target.value)} />
        </Field>
        <div className="f" style={{ justifyContent: "flex-end" }}>
          <button
            className="btn ghost"
            onClick={() => (d1 ? setDates([...dates, d1]) : toast("Escolha a data.", "erro"))}
          >
            Adicionar
          </button>
        </div>
      </div>
      <div className="fgrid">
        <Field label="De">
          <input
            type="date"
            value={interval.from}
            onChange={(e) => setInterval({ ...interval, from: e.target.value })}
          />
        </Field>
        <Field label="Até">
          <input
            type="date"
            value={interval.to}
            onChange={(e) => setInterval({ ...interval, to: e.target.value })}
          />
        </Field>
        <div className="f" style={{ justifyContent: "flex-end" }}>
          <label className="ck">
            <input
              type="checkbox"
              checked={interval.businessDays}
              onChange={(e) => setInterval({ ...interval, businessDays: e.target.checked })}
            />{" "}
            Só seg. a sex.
          </label>
          <button className="btn ghost" onClick={addInterval}>
            Adicionar intervalo
          </button>
        </div>
      </div>
      <div className="pa-datas">
        {sorted.length ? (
          sorted.map((d) => (
            <span key={d} className={"pa-chip" + (d <= today ? " passou" : "")}>
              {formatDateBr(d)}{" "}
              <button
                type="button"
                title="Tirar"
                onClick={() => setDates(dates.filter((x) => x !== d))}
              >
                ×
              </button>
            </span>
          ))
        ) : (
          <small>Nenhuma data.</small>
        )}
      </div>
    </div>
  );
}

/** painel Colaboradores: empresa, filtro e marcação dos escolhidos */
function SchedulePersons({ s }: { s: Editor }) {
  const {
    companies,
    persons,
    setPersons,
    effectiveCompany,
    setCompany,
    filter,
    setFilter,
    visiblePersons,
  } = s;
  return (
    <div className="panel-card">
      <h3>
        <i className="ti ti-users" /> Colaboradores <small>({persons.size} escolhido(s))</small>
      </h3>
      <div className="fgrid">
        <Field label="Empresa">
          <select
            value={String(effectiveCompany)}
            onChange={(e) => setCompany(Number(e.target.value))}
          >
            {(companies ?? []).map((x) => (
              <option key={x.id} value={String(x.id)}>
                {companyName(x)}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Filtrar">
          <input
            value={filter}
            onChange={(e) => setFilter(e.target.value)}
            placeholder="Nome ou crachá"
          />
        </Field>
      </div>
      <label className="ck">
        <input
          type="checkbox"
          checked={visiblePersons.length > 0 && visiblePersons.every((x) => persons.has(x.id))}
          onChange={(e) => {
            const m = new Map(persons);
            for (const x of visiblePersons) {
              if (e.target.checked) m.set(x.id, x);
              else m.delete(x.id);
            }
            setPersons(m);
          }}
        />{" "}
        Marcar / desmarcar todos da lista
      </label>
      <div className="pa-pes">
        {visiblePersons.length ? (
          visiblePersons.map((x) => (
            <label key={x.id} className="ck">
              <input
                type="checkbox"
                checked={persons.has(x.id)}
                onChange={(e) => {
                  const m = new Map(persons);
                  if (e.target.checked) m.set(x.id, x);
                  else m.delete(x.id);
                  setPersons(m);
                }}
              />{" "}
              {x.name} <small>{x.badge}</small>
            </label>
          ))
        ) : (
          <small>Ninguém.</small>
        )}
      </div>
    </div>
  );
}
