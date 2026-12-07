import { Field } from "../common/Field";
import { useToast } from "../common/Toast";
import {
  DSR_EV,
  INCONSISTENCY_KINDS,
  OPT_EVENT,
  SUGGESTION_KINDS,
} from "../../utils/registrations/others";
import { RegistrationNotice, EditorHeader, QuestionDialog, nextCode, Req, Section } from "./shared";
import type { Categories, EventListItem, Summary } from "./othersTypes";
import { EditSummary } from "./EditSummary";
import { useEventEditor } from "./useEventEditor";
import { deleteRegistration } from "../../service/registrations";

type EventRecord = Record<string, string | number | boolean | null>;
type ChangeField = (k: string, v: string | boolean | number | null) => void;

export function EditEvent({
  id,
  list,
  categories,
  onClose,
  onSaved,
}: {
  id: number | null;
  list: EventListItem[];
  categories: Categories;
  onClose: () => void;
  onSaved: (id: number) => void;
}) {
  const {
    toast,
    dirty,
    setDirty,
    canLeave,
    errors,
    e,
    summaries,
    editSummary,
    setEditSummary,
    question,
    setQuestion,
    saving,
    loadSummaries,
    change,
    save,
  } = useEventEditor(id, list, onSaved);
  if (!e) return <div className="empty-state">Carregando…</div>;
  const ck = (k: string, t: string) => (
    <label key={k} className="ck">
      <input type="checkbox" checked={!!e[k]} onChange={(x) => change(k, x.target.checked)} /> {t}
    </label>
  );
  return (
    <>
      <EditorHeader
        title={id ? `Evento – ${e.code} ${e.description}` : "Novo evento"}
        dirty={dirty}
        saving={saving}
        onBack={() => canLeave() && onClose()}
        onSave={save}
        onDelete={
          id
            ? () =>
                setQuestion({
                  title: "Excluir evento",
                  text: `Excluir o evento "${e.code} – ${e.description}"?\nOs valores já calculados continuam no histórico.`,
                  ok: "Excluir",
                  danger: true,
                  action: () =>
                    deleteRegistration("eventRegistrations", id)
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
      <Section icon="ti-tag" title="Dados principais">
        <div className="cad-grid">
          <Field label={<Req t="Código" />} className="c2">
            <input
              type="number"
              min={1}
              data-campo="code"
              className={errors.tem("code") ? "erro" : undefined}
              value={String(e.code ?? "")}
              onChange={(x) => change("code", x.target.value)}
            />
          </Field>
          <Field label={<Req t="Descrição" />} className="c7">
            <input
              data-campo="description"
              className={errors.tem("description") ? "erro" : undefined}
              maxLength={100}
              value={String(e.description ?? "")}
              placeholder="Ex.: HORA EXTRA 60%"
              onChange={(x) => change("description", x.target.value)}
            />
          </Field>
          <div className="f c3">
            <label htmlFor="ev-fator">Fator (multiplicador)</label>
            <input
              id="ev-fator"
              value={String(e.factor ?? "")}
              placeholder="Ex.: 1,60"
              onChange={(x) => change("factor", x.target.value)}
            />
            <div className="ajuda">Usado nos valores e na tabela de hora extra.</div>
          </div>
        </div>
      </Section>
      <EventNatureSection e={e} change={change} categories={categories} />
      <EventKindsSection e={e} change={change} />
      <EventSummarySection
        e={e}
        change={change}
        summaries={summaries}
        onNew={() => setEditSummary("novo")}
        onEdit={setEditSummary}
      />
      <Section icon="ti-settings" title="Opções">
        <div className="cad-grid">
          <div className="c6">
            {ck("mirror", "Mostrar no espelho do colaborador (app/web)")}
            <Field label="Texto no espelho">
              <input
                maxLength={30}
                value={String(e.mirrorText ?? "")}
                onChange={(x) => change("mirrorText", x.target.value)}
              />
            </Field>
            {OPT_EVENT.map(([k, t]) => ck(k, t))}
          </div>
          <div className="c6">
            <b style={{ fontSize: 12.5 }}>Reflexo no DSR para:</b>
            {DSR_EV.map(([k, t]) => ck(k, t))}
          </div>
        </div>
      </Section>
      {editSummary ? (
        <EditSummary
          r={
            editSummary === "novo"
              ? {
                  id: 0,
                  code: nextCode(summaries),
                  description: "",
                  generatesSummary: true,
                  payroll: true,
                }
              : editSummary
          }
          onClose={() => setEditSummary(null)}
          onSaved={(rid) => {
            setEditSummary(null);
            void loadSummaries().then(() => change("summaryId", rid));
          }}
        />
      ) : null}
      {errors.janela}
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}

/** natureza do evento (positivo ou negativo) */
function EventNatureSection({
  e,
  change,
  categories,
}: {
  e: EventRecord;
  change: ChangeField;
  categories: Categories;
}) {
  return (
    <Section icon="ti-plus-minus" title="Natureza (positivo ou negativo)">
      <RegistrationNotice info>
        Define se o evento soma para o colaborador (provento/crédito) ou desconta
        (falta/atraso/débito). É usada no dashboard e nos indicadores.
      </RegistrationNotice>
      <div className="cad-grid">
        <Field label="Natureza" className="c6">
          <select
            value={String(e.category ?? "")}
            onChange={(x) => change("category", x.target.value)}
          >
            <option value="">— não classificado —</option>
            <optgroup label="Positivos (proventos / créditos)">
              {categories
                .filter((v) => v.sign === "+")
                .map((v) => (
                  <option key={v.code} value={v.code}>
                    + {v.name}
                  </option>
                ))}
            </optgroup>
            <optgroup label="Negativos (descontos / débitos)">
              {categories
                .filter((v) => v.sign === "-")
                .map((v) => (
                  <option key={v.code} value={v.code}>
                    − {v.name}
                  </option>
                ))}
            </optgroup>
          </select>
        </Field>
      </div>
    </Section>
  );
}

/** um select de categoria: vazio ("automática") só aparece no evento novo, que ainda não tem a gravada */
function KindSelect({
  id,
  value,
  options,
  onChange,
}: {
  id: string;
  value: string;
  options: Array<[string, string]>;
  onChange: (v: string) => void;
}) {
  return (
    <select id={id} value={value} onChange={(x) => onChange(x.target.value)}>
      {value === "" ? <option value="">Automática (pela descrição)</option> : null}
      {options.map(([v, t]) => (
        <option key={v} value={v}>
          {t}
        </option>
      ))}
    </select>
  );
}

/** categorias do evento nas regras (sugestão de ponto e tratamento coletivo), independentes da descrição */
function EventKindsSection({ e, change }: { e: EventRecord; change: ChangeField }) {
  return (
    <Section icon="ti-category" title="Categorias nas regras do ponto">
      <RegistrationNotice info>
        Dizem como o evento entra na sugestão de batidas e no tratamento coletivo. Ficam gravadas no
        evento: renomear a descrição não muda a categoria.
      </RegistrationNotice>
      <div className="cad-grid">
        <div className="f c6">
          <label htmlFor="ev-sugestao">Categoria na sugestão de ponto</label>
          <KindSelect
            id="ev-sugestao"
            value={String(e.suggestionKind ?? "")}
            options={SUGGESTION_KINDS}
            onChange={(v) => change("suggestionKind", v)}
          />
        </div>
        <div className="f c6">
          <label htmlFor="ev-coletivo">Categoria no tratamento coletivo</label>
          <KindSelect
            id="ev-coletivo"
            value={String(e.inconsistencyKind ?? "")}
            options={INCONSISTENCY_KINDS}
            onChange={(v) => change("inconsistencyKind", v)}
          />
        </div>
      </div>
    </Section>
  );
}

/** evento de resumo / folha, com atalhos para criar e editar */
function EventSummarySection({
  e,
  change,
  summaries,
  onNew,
  onEdit,
}: {
  e: EventRecord;
  change: ChangeField;
  summaries: Summary[];
  onNew: () => void;
  onEdit: (r: Summary) => void;
}) {
  const toast = useToast();
  return (
    <Section icon="ti-file-invoice" title="Resumo e folha de pagamento">
      <div className="cad-grid">
        <div className="f c8">
          <label htmlFor="ev-resumo">Evento de resumo / folha</label>
          <div className="ev-sel">
            <select
              id="ev-resumo"
              value={e.summaryId ? String(e.summaryId) : ""}
              onChange={(x) => change("summaryId", x.target.value ? Number(x.target.value) : null)}
            >
              <option value="">— não gera resumo / não vai para a folha —</option>
              {summaries.map((r) => (
                <option key={r.id} value={String(r.id)}>
                  {r.code} – {r.description}
                  {r.payroll ? " · folha" : ""}
                  {r.generatesSummary ? " · resumo" : ""}
                </option>
              ))}
            </select>
            <button
              className="btn ghost"
              title="Novo evento de resumo/folha"
              aria-label="Novo evento de resumo/folha"
              onClick={() => onNew()}
            >
              <i className="ti ti-plus" />
            </button>
            <button
              className="btn ghost"
              title="Editar o selecionado"
              aria-label="Editar o selecionado"
              onClick={() => {
                const r = summaries.find((x) => x.id === Number(e.summaryId));
                if (!r) return toast("Selecione um evento de resumo.", "erro");
                onEdit(r);
              }}
            >
              <i className="ti ti-pencil" />
            </button>
          </div>
          <div className="ajuda">
            O evento de resumo agrupa eventos para o fechamento. Marque nele se <b>gera resumo</b>{" "}
            (aparece no espelho/fechamento) e se <b>vai para a folha</b> (exportação).
          </div>
        </div>
      </div>
    </Section>
  );
}
