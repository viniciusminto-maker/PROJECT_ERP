import { Field } from "../common/Field";
import {
  ABBREVIATION,
  TYPES,
  weekTotal,
  type Day,
  type ScheduleListItem,
} from "../../utils/registrations/schedules";
import {
  RegistrationNotice,
  EditorHeader,
  TimeInput,
  hhmm,
  QuestionDialog,
  Req,
  Section,
} from "./shared";
import { useScheduleEditor } from "./useScheduleEditor";
import { DaysTable, FlexibleMealTable } from "./ScheduleDays";
import { deleteRegistration } from "../../service/registrations";

export function EditSchedule({
  id,
  duplicate,
  list,
  onClose,
  onSaved,
}: {
  id: number | null;
  duplicate: boolean;
  list: ScheduleListItem[];
  onClose: () => void;
  onSaved: (id: number) => void;
}) {
  const {
    toast,
    dirty,
    setDirty,
    canLeave,
    errors,
    h,
    question,
    setQuestion,
    saving,
    saveId,
    change,
    changeDay,
    workdays,
    switchDayType,
    copyDay,
    save,
  } = useScheduleEditor(id, duplicate, list, onSaved);
  if (!h) return <div className="empty-state">Carregando…</div>;
  const currentType = h.type;
  const assessment = currentType === "workday" ? "workday" : "british";
  const week = weekTotal(workdays);
  const time = (d: Day, c: string, off = c !== "dayRollover" && d.type !== "workday") => (
    <div className="tempo-box">
      <TimeInput
        value={String(d[c] ?? "")}
        onChange={(v) => changeDay(d.index, { [c]: v })}
        field={`${ABBREVIATION[d.index]}.${c}`}
        error={errors.tem(`${ABBREVIATION[d.index]}.${c}`)}
        disabled={off}
      />
      <button
        type="button"
        className={"dia-n d" + (Number(d[c + "Day"]) || 1)}
        title="Dia da marcação: 1 = mesmo dia, 2 = dia seguinte, 3 = dois dias depois"
        onClick={() => changeDay(d.index, { [c + "Day"]: ((Number(d[c + "Day"]) || 1) % 3) + 1 })}
      >
        {Number(d[c + "Day"]) || 1}
      </button>
    </div>
  );
  return (
    <>
      <EditorHeader
        title={saveId ? `Edição de horário – ${h.code} ${h.description}` : "Novo horário"}
        dirty={dirty}
        saving={saving}
        onBack={() => canLeave() && onClose()}
        onSave={save}
        onDelete={
          saveId
            ? () =>
                setQuestion({
                  title: "Excluir horário",
                  text: `Deseja excluir o horário "${h.code} – ${h.description}"?`,
                  ok: "Excluir",
                  danger: true,
                  action: () =>
                    deleteRegistration("schedules", saveId)
                      .then((r) => {
                        toast(r.message ?? "Excluído.");
                        setDirty(false);
                        onClose();
                      })
                      .catch(errors.mostrar),
                })
            : undefined
        }
      />
      <Section icon="ti-clock" title="Dados principais">
        <div className="cad-grid">
          <Field label={<Req t="Código" />} className="c2">
            <input
              type="number"
              min={1}
              data-campo="code"
              className={errors.tem("code") ? "erro" : undefined}
              value={String(h.code)}
              onChange={(e) => change({ code: e.target.value })}
            />
          </Field>
          <Field label={<Req t="Nome" />} className="c6">
            <input
              data-campo="description"
              className={errors.tem("description") ? "erro" : undefined}
              maxLength={80}
              value={h.description}
              placeholder="Ex.: 08:00 12:00 13:00 17:00"
              onChange={(e) => change({ description: e.target.value })}
            />
          </Field>
          <Field label={<Req t="Apuração" />} className="c4">
            <select
              data-campo="type"
              className={errors.tem("type") ? "erro" : undefined}
              value={assessment}
              onChange={(e) =>
                change({ type: e.target.value === "workday" ? "workday" : "british" })
              }
            >
              <option value="british">Britânico (horário fixo)</option>
              <option value="workday">Jornada</option>
            </select>
          </Field>
          <div className="c12 hor-opcao">
            <label className="ck">
              <input
                type="checkbox"
                className="sem-switch"
                data-campo="compensatesLateness"
                disabled={assessment === "workday"}
                checked={currentType === "compensatesLateness"}
                onChange={(e) =>
                  change({ type: e.target.checked ? "compensatesLateness" : "british" })
                }
              />
              <span>
                <b>Compensa atraso com hora extra</b>{" "}
                <small className="muted">
                  — só no britânico: os atrasos do dia são descontados das horas extras do mesmo dia
                </small>
              </span>
            </label>
          </div>
          <div className="c12">
            <RegistrationNotice info>{TYPES[currentType]?.ajuda}</RegistrationNotice>
          </div>
        </div>
      </Section>
      <Section
        icon="ti-calendar-week"
        title="Configuração dos dias"
        dir={
          <>
            Jornada semanal: <b>{hhmm(week) || "00:00"}</b>
          </>
        }
      >
        <DaysTable
          h={h}
          workdays={workdays}
          time={time}
          switchDayType={switchDayType}
          changeDay={changeDay}
          copyDay={copyDay}
        />
      </Section>
      <Section icon="ti-tools-kitchen-2" title="Refeição flexível">
        <FlexibleMealTable h={h} time={time} changeDay={changeDay} />
        <div className="hor-opcao" style={{ marginTop: 8 }}>
          <label className="ck">
            <input
              type="checkbox"
              className="sem-switch"
              data-campo="singleFlexible"
              checked={!!h.singleFlexible}
              onChange={(e) => change({ singleFlexible: e.target.checked })}
            />
            <span>
              <b>Flexível único</b>{" "}
              <small className="muted">— mesma regra do sistema anterior</small>
            </span>
          </label>
        </div>
        <div className="legenda">
          <span>
            • A refeição pode ser feita em qualquer horário dentro da faixa: o cálculo não gera
            atraso de refeição por sair ou voltar em outro horário, desde que respeite o tempo do
            intervalo. Use o <b>2</b> se a faixa passar da meia-noite.
          </span>
        </div>
      </Section>
      {errors.janela}
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}
