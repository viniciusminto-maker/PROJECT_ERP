import { Field } from "../common/Field";
import { EditorHeader, QuestionDialog, Req, Section, EventSelect } from "./shared";
import type { ClassHour } from "./othersTypes";
import { Teachers } from "./Teachers";
import { useClassHourEditor } from "./useClassHourEditor";
import { deleteRegistration } from "../../service/registrations";

export function EditClassHour({
  id,
  list,
  onClose,
  onSaved,
}: {
  id: number | null;
  list: ClassHour[];
  onClose: () => void;
  onSaved: (id: number | null) => void;
}) {
  const {
    toast,
    events,
    dirty,
    setDirty,
    canLeave,
    errors,
    h,
    question,
    setQuestion,
    saving,
    s,
    change,
    save,
  } = useClassHourEditor(id, list, onSaved);
  const num = (k: string, caption: React.ReactNode, max: number, title?: string) => (
    <Field label={caption} className="c3">
      <input
        type="number"
        min={0}
        max={max}
        data-campo={k}
        className={errors.tem(k) ? "erro" : undefined}
        title={title}
        value={s(k)}
        onChange={(x) => change(k, x.target.value)}
      />
    </Field>
  );
  const ev = (k: string, caption: React.ReactNode, cls = "c6") => (
    <Field label={caption} className={cls}>
      <EventSelect
        value={s(k) || null}
        onChange={(v) => change(k, v ?? "")}
        events={events}
        empty="— escolha —"
        field={k}
        error={errors.tem(k)}
      />
    </Field>
  );
  return (
    <>
      <EditorHeader
        title={id ? `Hora-aula ${s("code")} – ${s("description")}` : "Nova hora-aula"}
        dirty={dirty}
        saving={saving}
        onBack={() => canLeave() && onClose()}
        onSave={save}
        onDelete={
          id
            ? () =>
                setQuestion({
                  title: "Excluir hora-aula",
                  text: `Excluir a hora-aula "${s("description")}"?`,
                  ok: "Excluir",
                  danger: true,
                  action: () =>
                    deleteRegistration("classHours", id)
                      .then((r) => {
                        toast(r.message ?? "Excluída.");
                        setDirty(false);
                        onClose();
                      })
                      .catch(errors.mostrar),
                })
            : undefined
        }
      />
      <Section icon="ti-school" title="Aula">
        <div className="cad-grid">
          <Field label={<Req t="Código" />} className="c2">
            <input
              type="number"
              min={1}
              data-campo="code"
              className={errors.tem("code") ? "erro" : undefined}
              value={s("code")}
              onChange={(x) => change("code", x.target.value)}
            />
          </Field>
          <Field label={<Req t="Descrição" />} className="c6">
            <input
              data-campo="description"
              className={errors.tem("description") ? "erro" : undefined}
              maxLength={80}
              value={s("description")}
              placeholder="Ex.: 1ª aula da manhã"
              onChange={(x) => change("description", x.target.value)}
            />
          </Field>
          <Field label={<Req t="Início" />} className="c2">
            <input
              type="time"
              data-campo="start"
              value={s("start")}
              onChange={(x) => change("start", x.target.value)}
            />
          </Field>
          <Field label={<Req t="Fim" />} className="c2">
            <input
              type="time"
              data-campo="end"
              value={s("end")}
              onChange={(x) => change("end", x.target.value)}
            />
          </Field>
          {num(
            "minutes",
            <Req t="Vale (minutos)" />,
            600,
            "Quanto a aula vale no cálculo (ex.: 50 para uma hora-aula de 50 min)",
          )}
          {num("lateTolerance", "Tolerância de atraso (min)", 600)}
          {num("earlyLeaveTolerance", "Tolerância de saída (min)", 600)}
          {num(
            "minimumPresence",
            "Presença mínima para contar (%)",
            100,
            "Se ficou menos que este % da aula, ela não conta como dada",
          )}
        </div>
        <label className="ck">
          <input
            type="checkbox"
            checked={!!h.deductsLateness}
            onChange={(x) => change("deductsLateness", x.target.checked)}
          />{" "}
          Desconta o atraso da aula
        </label>
        <label className="ck">
          <input
            type="checkbox"
            checked={!!h.singleLateness}
            onChange={(x) => change("singleLateness", x.target.checked)}
          />{" "}
          Atraso único (conta uma vez no dia)
        </label>
      </Section>
      <Section icon="ti-list-numbers" title="Eventos">
        <div className="cad-grid">
          {ev("givenEventId", <Req t="Aula dada" />)}
          {ev("notGivenEventId", <Req t="Aula não dada" />)}
          {ev("absenceEventId", <Req t="Falta na aula" />)}
        </div>
        <label className="ck">
          <input
            type="checkbox"
            checked={!!h.bonus}
            onChange={(x) => change("bonus", x.target.checked)}
          />{" "}
          Prêmio por aula (sobre as faltas)
        </label>
        {h.bonus ? (
          <div className="cad-grid">
            <Field label="Fator do prêmio" className="c3">
              <input
                value={s("bonusFactor")}
                onChange={(x) => change("bonusFactor", x.target.value)}
              />
            </Field>
            {ev("bonusEventId", "Evento do prêmio")}
          </div>
        ) : null}
      </Section>
      {id ? <Teachers hId={id} description={s("description")} /> : null}
      {errors.janela}
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}
