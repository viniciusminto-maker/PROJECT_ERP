/* Jornada da pessoa: horário ou escala, com vigência */
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import type { ItemLookup, Roster } from "./sectionTypes";
import { PreviewDialog } from "./WorkdayPreviewDialog";
import { useWorkday, type Validity, type WorkdayApi } from "./useWorkday";

/* ---------- jornada: horário ou escala, com vigência ---------- */
export function Workday({
  pk,
  schedules,
  rosters,
  version,
  onChanged,
}: {
  pk: number;
  schedules: ItemLookup[];
  rosters: Roster[];
  version: number;
  /** setter estável (useState) do pai: horário atual segundo a jornada */ onChanged: (
    scheduleId: number | null,
  ) => void;
}) {
  const { j, error, ed, v, setV, preview, setPreview, editItem, send, save } = useWorkday(
    pk,
    version,
    onChanged,
  );
  if (error) return <Notice text={error} />;
  if (!j) return <div className="msg-vazio">Carregando a jornada…</div>;
  return (
    <div>
      {(j.alerts ?? []).map((a, i) => (
        <div key={i} className="aviso" style={{ margin: "4px 0" }}>
          <i className="ti ti-alert-triangle" />
          <span>{a}</span>
        </div>
      ))}
      <ValidityHistory
        j={j}
        ed={ed}
        onEdit={editItem}
        onDelete={(h) => void send(h.id, "DELETE", undefined, "Excluir vigência", "Excluir")}
      />
      <div className="px-vig">
        <b>{ed ? "Editar vigência" : "Nova vigência"}</b>
        <div className="fgrid" style={{ marginTop: 6 }}>
          <Field label="Tipo">
            <select value={v.type} onChange={(e) => setV({ ...v, type: e.target.value })}>
              <option value="H">Horário</option>
              <option value="E">Escala</option>
            </select>
          </Field>
          {v.type === "H" ? (
            <Field label="Horário">
              <select
                value={v.scheduleId}
                onChange={(e) => setV({ ...v, scheduleId: e.target.value })}
              >
                <option value="">— escolha —</option>
                {schedules.map((h) => (
                  <option key={h.id} value={String(h.id)}>
                    {h.code} – {h.label}
                  </option>
                ))}
              </select>
            </Field>
          ) : (
            <Field label="Escala">
              <select value={v.rosterId} onChange={(e) => setV({ ...v, rosterId: e.target.value })}>
                <option value="">
                  {rosters.length ? "— escolha —" : "Nenhuma escala cadastrada"}
                </option>
                {rosters.map((x) => (
                  <option key={x.id} value={String(x.id)}>
                    {x.code} – {x.description}
                  </option>
                ))}
              </select>
            </Field>
          )}
          <Field label="De">
            <input
              type="date"
              value={v.start}
              onChange={(e) => setV({ ...v, start: e.target.value })}
            />
          </Field>
          <Field
            label={
              <>
                Até <small>(vazio = em diante)</small>
              </>
            }
          >
            <input
              type="date"
              value={v.end}
              onChange={(e) => setV({ ...v, end: e.target.value })}
            />
          </Field>
        </div>
        <div style={{ display: "flex", gap: 8, marginTop: 8 }}>
          <button type="button" className="btn primary" onClick={save}>
            <i className="ti ti-device-floppy" /> {ed ? "Salvar alteração" : "Incluir vigência"}
          </button>
          {ed ? (
            <button type="button" className="btn ghost" onClick={() => editItem(null)}>
              Cancelar edição
            </button>
          ) : null}
          <small style={{ color: "var(--text-muted-fg)", alignSelf: "center" }}>
            O sistema ajusta o resto do histórico (divide, encurta, preenche buracos) e mostra antes
            de gravar.
          </small>
        </div>
      </div>
      {preview ? (
        <PreviewDialog
          title={preview.title}
          p={preview.p}
          ok={preview.ok}
          onNo={() => setPreview(null)}
          onYes={() => void preview.resend()}
        />
      ) : null}
    </div>
  );
}

/** histórico de vigências (editar / excluir cada uma) */
function ValidityHistory({
  j,
  ed,
  onEdit,
  onDelete,
}: {
  j: WorkdayApi;
  ed: Validity | null;
  onEdit: (h: Validity) => void;
  onDelete: (h: Validity) => void;
}) {
  return (
    <table className="px-hist">
      <thead>
        <tr>
          <th>Tipo</th>
          <th>Jornada</th>
          <th>De</th>
          <th>Até</th>
          <th />
        </tr>
      </thead>
      <tbody>
        {j.history.length ? (
          j.history.map((h) => (
            <tr key={h.id} className={ed?.id === h.id ? "editando" : ""}>
              <td>{h.type === "E" ? "Escala" : "Horário"}</td>
              <td>
                {h.code != null ? `${h.code} – ` : ""}
                {h.description}
              </td>
              <td>{formatDateBr(h.start)}</td>
              <td>{h.end ? formatDateBr(h.end) : <b>em diante</b>}</td>
              <td style={{ textAlign: "right", whiteSpace: "nowrap" }}>
                <button
                  type="button"
                  className="btn ghost mini"
                  title="Editar"
                  onClick={() => onEdit(h)}
                >
                  <i className="ti ti-pencil" />
                </button>{" "}
                <button
                  type="button"
                  className="btn ghost mini"
                  title="Excluir"
                  onClick={() => onDelete(h)}
                >
                  <i className="ti ti-trash" />
                </button>
              </td>
            </tr>
          ))
        ) : (
          <tr>
            <td colSpan={5} style={{ color: "var(--text-muted-fg)" }}>
              Sem histórico: vale {j.current?.type === "E" ? "a escala" : "o horário"} do cadastro (
              {j.current?.description ?? "—"}) desde a admissão
              {j.admissionDate ? ` (${formatDateBr(j.admissionDate)})` : ""}.
            </td>
          </tr>
        )}
      </tbody>
    </table>
  );
}
