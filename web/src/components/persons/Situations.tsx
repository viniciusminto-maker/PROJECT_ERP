/* Férias, afastamentos e desligamento da pessoa */
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import { situationRowClass } from "../../utils/persons/sections";
import { useSituations } from "./useSituations";

/* ---------- férias, afastamentos e desligamento ---------- */
export function Situations({ pk, onChanged }: { pk: number; onChanged: () => void }) {
  const { data, error, ed, f, setF, alertMsg, termination, days, editItem, save, remove } =
    useSituations(pk, onChanged);
  if (error) return <Notice text={error} />;
  if (!data) return <div className="msg-vazio">Carregando…</div>;
  return (
    <div>
      <div className="fgrid" style={{ alignItems: "end" }}>
        <Field label="Tipo">
          <select value={f.type} onChange={(e) => setF({ ...f, type: e.target.value })}>
            {data.types.map((t) => (
              <option key={t}>{t}</option>
            ))}
          </select>
        </Field>
        {!termination ? (
          <Field label="Início">
            <input
              type="date"
              value={f.start}
              onChange={(e) => setF({ ...f, start: e.target.value })}
            />
          </Field>
        ) : null}
        <Field label={termination ? "Data do desligamento" : "Fim (retorno previsto)"}>
          <input type="date" value={f.end} onChange={(e) => setF({ ...f, end: e.target.value })} />
        </Field>
        <Field label="Observação">
          <input
            value={f.notes}
            maxLength={200}
            onChange={(e) => setF({ ...f, notes: e.target.value })}
          />
        </Field>
        <div className="f" style={{ display: "flex", gap: 6, flexDirection: "row" }}>
          <button type="button" className="btn primary" onClick={save}>
            <i className={"ti " + (ed ? "ti-device-floppy" : "ti-plus")} />{" "}
            {ed ? "Salvar alteração" : "Lançar"}
          </button>
          {ed ? (
            <button type="button" className="btn ghost" onClick={() => editItem(null)}>
              Cancelar
            </button>
          ) : null}
        </div>
      </div>
      <div style={{ fontSize: 12, color: "var(--text-muted-fg)", minHeight: 16 }}>
        {days === null ? (
          ""
        ) : days < 1 ? (
          <span style={{ color: "var(--red-fg)" }}>A data inicial é maior que a final.</span>
        ) : (
          <>
            {days} dia(s)
            {f.type === "Férias" && days > 30 ? (
              <span style={{ color: "var(--warn-fg)" }}> — acima de 30 dias</span>
            ) : null}
          </>
        )}
      </div>
      <Notice type="warn" text={alertMsg} />
      <table className="px-hist">
        <thead>
          <tr>
            <th>Tipo</th>
            <th>Início</th>
            <th>Fim</th>
            <th>Dias</th>
            <th>Obs.</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {data.items.length ? (
            data.items.map((s) => (
              <tr key={s.id} className={situationRowClass(s.type, ed?.id === s.id)}>
                <td>
                  <b>{s.type}</b>
                </td>
                <td>{formatDateBr(s.start)}</td>
                <td>{formatDateBr(s.end)}</td>
                <td>{s.days ?? ""}</td>
                <td>{s.notes || s.justification || ""}</td>
                <td style={{ textAlign: "right", whiteSpace: "nowrap" }}>
                  <button
                    type="button"
                    className="btn ghost mini"
                    title="Editar"
                    onClick={() => editItem(s)}
                  >
                    <i className="ti ti-pencil" />
                  </button>{" "}
                  <button
                    type="button"
                    className="btn ghost mini"
                    title="Excluir"
                    onClick={() => remove(s)}
                  >
                    <i className="ti ti-trash" />
                  </button>
                </td>
              </tr>
            ))
          ) : (
            <tr>
              <td colSpan={6} style={{ color: "var(--text-muted-fg)" }}>
                Nenhum lançamento.
              </td>
            </tr>
          )}
        </tbody>
      </table>
    </div>
  );
}
