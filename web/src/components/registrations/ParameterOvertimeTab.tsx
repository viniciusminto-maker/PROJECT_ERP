/* Editor completo de Parâmetros › abas "Tabela de HE diurna/noturna" (faixas por dia da semana) */
import { useState } from "react";
import { Field } from "../common/Field";
import {
  OVERTIME_ORDER,
  OVERTIME_WEEK,
  applyDayQuestion,
  applyDayTo,
  changeOvertimeDay,
  overtimeDayConfig,
  overtimeDayEnabled,
  type OvertimeBand,
  type OvertimeDay,
  type OvertimeTable,
} from "../../utils/registrations/parameters";
import {
  RegistrationNotice,
  eventFactor,
  TimeInput,
  QuestionDialog,
  Req,
  EventSelect,
  useFieldErrors,
  type EventItem,
  type Question,
} from "./shared";

export function ParameterOvertimeTab({
  type,
  table: t,
  events,
  errors,
  onChange,
  create,
}: {
  type: "D" | "N";
  table: OvertimeTable | null;
  events: EventItem[];
  errors: ReturnType<typeof useFieldErrors>;
  onChange: (t: OvertimeTable) => void;
  create: () => void;
}) {
  const [day, setDay] = useState(1);
  const [question, setQuestion] = useState<Question | null>(null);
  const name = type === "D" ? "diurna" : "noturna";
  if (!t)
    return (
      <>
        <RegistrationNotice info>
          Nenhuma tabela de HE {name} ligada a este parâmetro.
          {type === "N" ? " Sem ela, a hora extra noturna usa a tabela diurna." : ""}
        </RegistrationNotice>
        <button className="btn primary" onClick={create}>
          <i className="ti ti-plus" /> Criar tabela {name}
        </button>
      </>
    );
  const enabled = (x: number) => overtimeDayEnabled(t, x);
  const d = t.week[day] ?? t.week[1];
  if (!d) return null;
  const changeDay = (p: Partial<OvertimeDay>) => onChange(changeOvertimeDay(t, day, p));
  const band = (n: number) => {
    const f = d.overtime[n] ?? null;
    const set = (v: OvertimeBand) =>
      changeDay({ overtime: d.overtime.map((x, k) => (k === n ? v : x)) });
    return (
      <div key={n} className="he-linha">
        <span>{n + 1}º intervalo</span>
        <TimeInput
          isLong
          value={f?.until ?? ""}
          title="Até quantas horas extras no dia esta faixa vale (99:59 = sem limite)"
          onChange={(v) => set(f ? { ...f, until: v } : null)}
          disabled={!f}
        />
        <EventSelect
          value={f?.eventId}
          onChange={(v) => set(v ? { eventId: v, until: f?.until || "99:59" } : null)}
          events={events}
        />
        <span className="fator">{eventFactor(events, f?.eventId)}</span>
        <button title="Limpar" aria-label="Limpar" onClick={() => set(null)}>
          <i className="ti ti-eraser" />
        </button>
      </div>
    );
  };
  const single = (k: "standby" | "meal" | "art71") => (
    <div className="he-linha sem-hora">
      <span>1º intervalo</span>
      <EventSelect
        value={d[k]?.eventId}
        onChange={(v) => changeDay({ [k]: v ? { eventId: v } : null })}
        events={events}
      />
      <span className="fator">{eventFactor(events, d[k]?.eventId)}</span>
      <button title="Limpar" aria-label="Limpar" onClick={() => changeDay({ [k]: null })}>
        <i className="ti ti-eraser" />
      </button>
    </div>
  );
  const copyFrom = (from: number) => {
    const o = t.week[from];
    if (!o) return;
    changeDay(overtimeDayConfig(o));
  };
  const applyTo = (target: number[]) =>
    setQuestion({
      title: "Aplicar configuração",
      text: applyDayQuestion(day, target),
      ok: "Aplicar",
      icon: "ti-copy",
      action: () => onChange(applyDayTo(t, d, day, target)),
    });
  const flag = (
    k:
      | "distinguishesRest"
      | "distinguishesCompensated"
      | "concatenatesNight"
      | "distinguishesMealStandby",
    txt: string,
  ) => (
    <label className="ck">
      <input
        type="checkbox"
        checked={t[k]}
        onChange={(e) => onChange({ ...t, [k]: e.target.checked })}
      />{" "}
      {txt}
    </label>
  );
  return (
    <>
      <div className="cad-grid">
        <Field label={<Req t="Código" />} className="c3">
          <input
            type="number"
            min={1}
            data-campo="overtimeTable.code"
            className={errors.tem("overtimeTable.code") ? "erro" : undefined}
            value={String(t.code ?? "")}
            onChange={(e) => onChange({ ...t, code: e.target.value })}
          />
        </Field>
        <Field label={<Req t="Descrição" />} className="c9">
          <input
            maxLength={100}
            data-campo="overtimeTable.description"
            className={errors.tem("overtimeTable.description") ? "erro" : undefined}
            value={t.description}
            onChange={(e) => onChange({ ...t, description: e.target.value })}
          />
        </Field>
        <div className="c6">
          {flag("distinguishesRest", "Diferenciar descanso do dia da semana")}
          {flag("distinguishesCompensated", "Diferenciar compensado do dia da semana")}
        </div>
        <div className="c6">
          {flag("concatenatesNight", "Distribuição noturna concatenada")}
          {flag("distinguishesMealStandby", "Diferenciar refeição em sobreaviso")}
        </div>
      </div>
      <div className="he-dias" style={{ marginTop: 12 }}>
        {OVERTIME_ORDER.map((x) => (
          <button
            key={x}
            className={
              (x === day ? "ativa" : "") + (enabled(x) && !t.week[x]?.overtime[0] ? " vazio" : "")
            }
            disabled={!enabled(x)}
            title={enabled(x) ? undefined : "Marque a opção de diferenciar para usar"}
            onClick={() => setDay(x)}
          >
            {OVERTIME_WEEK[x]}
          </button>
        ))}
      </div>
      {!d.overtime[0] ? (
        <RegistrationNotice>
          {OVERTIME_WEEK[day]} ainda não tem faixa de hora extra: as horas extras desse dia não
          serão pagas.
        </RegistrationNotice>
      ) : null}
      <div className="he-bloco">
        <h4>Horas extras</h4>
        {[0, 1, 2, 3].map(band)}
        <div className="ajuda">
          Ex.: 1º intervalo até 02:00 → HE 60%; 2º intervalo até 99:59 → HE 100%. O último intervalo
          deve ser 99:59.
        </div>
      </div>
      <div className="he-bloco">
        <h4>Sobreaviso</h4>
        {single("standby")}
      </div>
      <div className="he-bloco">
        <h4>Refeição</h4>
        {single("meal")}
      </div>
      <div className="he-bloco">
        <h4>Artigo 71 CLT</h4>
        {single("art71")}
      </div>
      <div className="cad-grid">
        <Field
          label={`Copiar a configuração de outro dia para ${OVERTIME_WEEK[day]}`}
          className="c6"
        >
          <select value="" onChange={(e) => e.target.value && copyFrom(Number(e.target.value))}>
            <option value="">— escolha o dia —</option>
            {OVERTIME_ORDER.filter((x) => x !== day).map((x) => (
              <option key={x} value={String(x)}>
                {OVERTIME_WEEK[x]}
              </option>
            ))}
          </select>
        </Field>
        <div className="f c6">
          <label>Aplicar {OVERTIME_WEEK[day]} em</label>
          <div className="ev-sel">
            <button className="btn ghost" onClick={() => applyTo([1, 2, 3, 4, 5])}>
              Seg a Sex
            </button>
            <button className="btn ghost" onClick={() => applyTo(OVERTIME_ORDER.filter(enabled))}>
              Todos os dias
            </button>
          </div>
        </div>
      </div>
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}
