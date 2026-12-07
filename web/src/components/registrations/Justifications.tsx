import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { RegistrationDialog, QuestionDialog, type Question } from "./shared";
import { filterJustifications, JUSTIFICATION_TYPES } from "../../utils/registrations/calendars";
import {
  useJustifications,
  type JustificationEdit,
  type JustificationItem,
  type JustificationOrder,
} from "./useJustifications";
import { deleteJustification } from "../../service/registrations";

/* ================= JUSTIFICATIVAS ================= */
export function Justifications() {
  const {
    lists,
    error,
    search,
    setSearch,
    order,
    setOrder,
    edit,
    setEdit,
    question,
    setQuestion,
    setN,
    terms,
    save,
  } = useJustifications();
  return (
    <>
      <PageHeader
        title="Justificativas"
        text="Os motivos que aparecem nas telas de ponto e de abono. Excluir não apaga o que já foi lançado: o motivo continua aparecendo."
      />
      <Notice text={error} />
      <div className="panel-card" style={{ padding: "12px 16px" }}>
        <Field label="Pesquisar (código ou descrição)" style={{ margin: 0 }}>
          <input
            value={search}
            placeholder="ex.: atestado, esquec, 12"
            autoComplete="off"
            onChange={(e) => setSearch(e.target.value)}
            onKeyDown={(e) => e.key === "Escape" && setSearch("")}
          />
        </Field>
      </div>
      {lists ? (
        JUSTIFICATION_TYPES.map(([t, heading, sub]) => (
          <JustificationPanel
            key={t}
            t={t}
            heading={heading}
            sub={sub}
            everyone={lists[t] ?? []}
            terms={terms}
            order={order}
            setOrder={setOrder}
            setEdit={setEdit}
            setQuestion={setQuestion}
            setN={setN}
          />
        ))
      ) : !error ? (
        <div className="empty-state">Carregando…</div>
      ) : null}
      {edit ? (
        <RegistrationDialog
          title={edit.j ? "Renomear justificativa" : "Nova justificativa"}
          icon="ti-file-check"
          onClose={() => setEdit(null)}
          buttons={
            <>
              <button className="btn ghost" onClick={() => setEdit(null)}>
                Cancelar
              </button>
              <button className="btn primary" onClick={save}>
                Salvar
              </button>
            </>
          }
        >
          <Field label="Descrição">
            <input
              autoFocus
              value={edit.text}
              onChange={(e) => setEdit((x) => (x ? { ...x, text: e.target.value } : x))}
              onKeyDown={(e) => e.key === "Enter" && void save()}
            />
          </Field>
        </RegistrationDialog>
      ) : null}
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}

/** um tipo de justificativa: lista filtrada e ordenada, com renomear e excluir */
function JustificationPanel({
  t,
  heading,
  sub,
  everyone,
  terms,
  order,
  setOrder,
  setEdit,
  setQuestion,
  setN,
}: {
  t: string;
  heading: string;
  sub: string;
  everyone: JustificationItem[];
  terms: string[];
  order: JustificationOrder;
  setOrder: (o: JustificationOrder) => void;
  setEdit: (e: JustificationEdit) => void;
  setQuestion: (q: Question) => void;
  setN: (f: (x: number) => number) => void;
}) {
  const toast = useToast();
  const l = filterJustifications(everyone, terms, order);
  const th = (col: "code" | "description", t: string, width?: number) => (
    <th
      className="th-ord"
      style={{ cursor: "pointer", width: width }}
      onClick={() =>
        setOrder(order.col === col ? { col, dir: order.dir === 1 ? -1 : 1 } : { col, dir: 1 })
      }
      title={`Ordenar por ${t.toLowerCase()}`}
    >
      {t}{" "}
      <i
        className={
          "ti " +
          (order.col !== col
            ? "ti-arrows-sort"
            : order.dir > 0
              ? "ti-sort-ascending"
              : "ti-sort-descending")
        }
      />
    </th>
  );
  return (
    <div key={t} className="panel-card">
      <h3>
        <i className="ti ti-file-check" /> {heading}{" "}
        <small style={{ fontWeight: 400, color: "var(--text-muted-fg)" }}>
          · {terms.length ? `${l.length} de ${everyone.length}` : everyone.length}
        </small>
        <button
          type="button"
          className="h3-action"
          style={{ border: 0, background: "none", font: "inherit" }}
          onClick={() => setEdit({ type: t, j: null, text: "" })}
        >
          + Nova
        </button>
      </h3>
      <p style={{ margin: "0 0 8px", color: "var(--text-muted-fg)", fontSize: 13 }}>{sub}</p>
      <table className="data-table">
        <thead>
          <tr>
            {th("code", "Código", 110)}
            {th("description", "Descrição")}
            <th style={{ width: 110 }} />
          </tr>
        </thead>
        <tbody>
          {l.map((j) => (
            <tr key={j.id}>
              <td>{j.code}</td>
              <td>
                <b>{j.description}</b>
              </td>
              <td style={{ textAlign: "right" }}>
                <button
                  className="btn-edit-row"
                  title="Renomear"
                  aria-label="Renomear"
                  onClick={() => setEdit({ type: t, j, text: j.description })}
                >
                  <i className="ti ti-pencil" />
                </button>{" "}
                <button
                  className="btn-edit-row"
                  title="Excluir"
                  aria-label="Excluir"
                  onClick={() =>
                    setQuestion({
                      title: "Excluir justificativa",
                      text: `Excluir a justificativa "${j.description}"? O que já foi lançado com ela continua mostrando o motivo.`,
                      ok: "Excluir",
                      danger: true,
                      action: () =>
                        deleteJustification(t, j.id)
                          .then((r) => {
                            toast(r.message ?? "Excluída.");
                            setN((x) => x + 1);
                          })
                          .catch((e: unknown) => toast(errorText(e), "erro")),
                    })
                  }
                >
                  <i className="ti ti-trash" />
                </button>
              </td>
            </tr>
          ))}
          {!l.length ? (
            <tr>
              <td colSpan={3} style={{ color: "var(--text-muted-fg)" }}>
                {terms.length ? "Nada encontrado com essa pesquisa." : "Nenhuma justificativa."}
              </td>
            </tr>
          ) : null}
        </tbody>
      </table>
    </div>
  );
}
