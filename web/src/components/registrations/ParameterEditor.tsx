/* Editor completo de Parâmetros: cabeçalho, código/descrição e as abas (eventos, cálculos, banco de horas, mensal, HE) */
import { Field } from "../common/Field";
import { newOvertimeTable, type PairList, type Tab } from "../../utils/registrations/parameters";
import { EditorHeader, QuestionDialog, nextCode, Req, Section } from "./shared";
import { ParameterCalcsTab } from "./ParameterCalcsTab";
import { ParameterHourBankTab } from "./ParameterHourBankTab";
import { ParameterOvertimeTab } from "./ParameterOvertimeTab";
import { ParameterEventsTab, ParameterMonthlyTab } from "./ParameterSimpleTabs";
import { useParameterEditor } from "./useParameterEditor";
import { deleteRegistration } from "../../service/registrations";

export function ParameterEditor({
  id,
  duplicate,
  list,
  onClose,
  onSaved,
}: {
  id: number;
  duplicate: boolean;
  list: PairList[];
  onClose: () => void;
  onSaved: (id: number) => void;
}) {
  const editor = useParameterEditor(id, duplicate, list, onSaved);
  const { toast, dirty, setDirty, canLeave, errors, events, overtimeTables, p } = editor;
  const { tab, setTab, question, setQuestion, saving, saveId } = editor;
  const { refresh, setHourBank, save, tabWithError } = editor;
  if (!p) return <div className="empty-state">Carregando…</div>;
  const hourBank = p.hourBank;
  const TABS: Array<[Tab, string, string]> = [
    ["eventos", "ti-list", "Eventos"],
    ["calculos", "ti-calculator", "Cálculos"],
    ["bh", "ti-building-bank", "Banco de horas"],
    ["mensal", "ti-calendar-month", "Mensal"],
    ["hed", "ti-sun", "Tabela de HE diurna"],
    ["hen", "ti-moon", "Tabela de HE noturna"],
  ];
  return (
    <>
      <EditorHeader
        title={saveId ? `Parâmetro – ${p.code} ${p.description}` : "Novo parâmetro"}
        dirty={dirty}
        saving={saving}
        onBack={() => canLeave() && onClose()}
        onSave={save}
        onDelete={
          saveId
            ? () =>
                setQuestion({
                  title: "Excluir parâmetro",
                  text: `Deseja excluir o parâmetro "${p.code} – ${p.description}"?`,
                  ok: "Excluir",
                  danger: true,
                  action: () =>
                    deleteRegistration("parameters", saveId)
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
      <Section>
        <div className="cad-grid">
          <Field label={<Req t="Código" />} className="c2">
            <input
              type="number"
              min={1}
              data-campo="code"
              className={errors.tem("code") ? "erro" : undefined}
              value={String(p.code ?? "")}
              onChange={(e) => refresh((x) => ({ ...x, code: e.target.value }))}
            />
          </Field>
          <Field label={<Req t="Descrição" />} className="c10">
            <input
              data-campo="description"
              className={errors.tem("description") ? "erro" : undefined}
              maxLength={100}
              value={p.description}
              onChange={(e) => refresh((x) => ({ ...x, description: e.target.value }))}
            />
          </Field>
        </div>
      </Section>
      <div className="cad-sec">
        <div className="cad-abas" role="tablist">
          {TABS.map(([a, ic, t]) => (
            <button
              key={a}
              role="tab"
              aria-selected={tab === a}
              className={(tab === a ? "ativa" : "") + (tabWithError(a) ? " tem-erro" : "")}
              onClick={() => setTab(a)}
            >
              <i className={"ti " + ic} /> {t}
              <span className="erro-dot" />
            </button>
          ))}
        </div>
        {tab === "eventos" ? <ParameterEventsTab editor={editor} p={p} /> : null}
        {tab === "calculos" ? <ParameterCalcsTab editor={editor} p={p} /> : null}
        {tab === "bh" ? (
          <ParameterHourBankTab
            hourBank={hourBank}
            setHourBank={setHourBank}
            events={events}
            errors={errors}
          />
        ) : null}
        {tab === "mensal" ? <ParameterMonthlyTab editor={editor} p={p} /> : null}
        {tab === "hed" || tab === "hen" ? (
          <ParameterOvertimeTab
            key={tab}
            type={tab === "hed" ? "D" : "N"}
            table={tab === "hed" ? p.dayOvertimeTable : p.nightOvertimeTable}
            events={events}
            errors={errors}
            onChange={(t) =>
              refresh((x) => ({
                ...x,
                [tab === "hed" ? "dayOvertimeTable" : "nightOvertimeTable"]: t,
              }))
            }
            create={() => {
              const t = newOvertimeTable(nextCode(overtimeTables), p, tab === "hed");
              refresh((x) => ({
                ...x,
                [tab === "hed" ? "dayOvertimeTable" : "nightOvertimeTable"]: t,
              }));
            }}
          />
        ) : null}
      </div>
      {errors.janela}
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}
