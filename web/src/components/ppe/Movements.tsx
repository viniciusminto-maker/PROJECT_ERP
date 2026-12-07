/* ================= MOVIMENTOS ================= */
import { ppeService } from "../../service/ppe";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { formatDateTimeBr, errorText } from "../../utils/format";
import { QuestionDialog } from "../timesheet/Dialogs";
import { movementStatusLabel, movementTypeLabel, statusColor } from "../../utils/ppe/materials";
import { movementReportParams } from "../../utils/ppe/dashboard";
import { Confirmation } from "./Confirmation";
import { DownloadReport } from "./DownloadReport";
import { openTerm } from "./files";
import { initialFilter } from "./movementFilter";
import { useMovements, type Movement } from "./useMovements";

type MovementsState = ReturnType<typeof useMovements>;

export function Movements() {
  const m = useMovements();
  const { f, setF, setApplied, list, error, sel, setSel, question, setQuestion } = m;
  const { finishingId, setFinishingId, generating, withTerm, applyFilter, batch, onDone, sel1 } = m;
  return (
    <>
      <PageHeader
        title="Movimentos e termos"
        text="Entregas, devoluções, transportes e descartes — filtre, abra o termo, conclua os pendentes, confirme a chegada dos que estão em trânsito ou baixe os termos em lote"
      >
        <DownloadReport type="movements" params={() => movementReportParams(f)} />
      </PageHeader>
      <Notice text={error} type="warn" />
      <div className="panel-card">
        <div className="epi-filtros">
          <Field label="Pessoa ou código">
            <input
              value={f.q}
              onChange={(e) => setF({ ...f, q: e.target.value })}
              onKeyDown={(e) => e.key === "Enter" && applyFilter()}
              placeholder="Nome, crachá ou ENT-000001"
            />
          </Field>
          <Field label="De" className="curto">
            <input
              type="date"
              value={f.from}
              onChange={(e) => setF({ ...f, from: e.target.value })}
            />
          </Field>
          <Field label="Até" className="curto">
            <input type="date" value={f.to} onChange={(e) => setF({ ...f, to: e.target.value })} />
          </Field>
          <Field label="Tipo">
            <select value={f.type} onChange={(e) => sel1("type", e.target.value)}>
              <option value="">Todos</option>
              <option value="DELIVERY">Entregas</option>
              <option value="RETURN">Devoluções</option>
              <option value="TRANSFER">Transportes</option>
              <option value="DISPOSAL">Descartes</option>
            </select>
          </Field>
          <Field label="Situação">
            <select value={f.status} onChange={(e) => sel1("status", e.target.value)}>
              <option value="">Todas</option>
              <option value="PENDING">Pendente</option>
              <option value="IN_TRANSIT">Em trânsito</option>
              <option value="COMPLETED">Concluído</option>
              <option value="CANCELLED">Cancelado</option>
            </select>
          </Field>
          <div className="acoes">
            <button className="btn primary" onClick={() => applyFilter()}>
              <i className="ti ti-filter" /> Filtrar
            </button>
            <button
              className="btn ghost"
              title="Limpar filtros"
              onClick={() => {
                const x = initialFilter();
                setF(x);
                setApplied(x);
              }}
            >
              <i className="ti ti-filter-off" />
            </button>
          </div>
        </div>
        <div className="epi-lote">
          <span>
            {list?.length ?? 0} movimento(s)
            {(list?.length ?? 0) >= 500 ? " (os 500 mais recentes — diminua o período)" : ""} ·{" "}
            {withTerm.length} com termo{sel.size ? ` · ${sel.size} marcado(s)` : ""}
          </span>
          <span className="epi-lote-bts">
            <button
              className="btn ghost"
              disabled={!sel.size || !!generating}
              onClick={() => void batch("zip")}
            >
              {generating === "zip" ? (
                <>
                  <i className="ti ti-loader-2" /> Gerando {sel.size} termo(s)…
                </>
              ) : (
                <>
                  <i className="ti ti-file-zip" /> Baixar termos (ZIP)
                </>
              )}
            </button>
            <button
              className="btn ghost"
              disabled={!sel.size || !!generating}
              onClick={() => void batch("pdf")}
            >
              {generating === "pdf" ? (
                <>
                  <i className="ti ti-loader-2" /> Gerando {sel.size} termo(s)…
                </>
              ) : (
                <>
                  <i className="ti ti-file-type-pdf" /> PDF único
                </>
              )}
            </button>
          </span>
        </div>
        <div className="rolagem">
          <table className="data-table">
            <thead>
              <tr>
                <th style={{ width: 34 }}>
                  <input
                    type="checkbox"
                    disabled={!withTerm.length}
                    checked={withTerm.length > 0 && withTerm.every((x) => sel.has(x.id))}
                    onChange={(e) =>
                      setSel(e.target.checked ? new Set(withTerm.map((x) => x.id)) : new Set())
                    }
                    title="Marcar todos os que têm termo"
                  />
                </th>
                <th>Código</th>
                <th>Quem</th>
                <th>Itens</th>
                <th>Quando</th>
                <th>Rosto</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {(list ?? []).map((x) => (
                <MovementRow key={x.id} x={x} m={m} />
              ))}
              {list && !list.length ? (
                <tr>
                  <td colSpan={7}>Nenhum movimento com esses filtros.</td>
                </tr>
              ) : null}
              {!list && !error ? (
                <tr>
                  <td colSpan={7}>Carregando…</td>
                </tr>
              ) : null}
            </tbody>
          </table>
        </div>
      </div>
      {finishingId !== null ? (
        <Confirmation
          title="Concluir"
          onCancel={() => setFinishingId(null)}
          onReady={(c) => void onDone(c)}
        />
      ) : null}
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}

/** um movimento: marcação, situação, quem, itens e as ações (termo, concluir, cancelar, chegou) */
function MovementRow({ x, m }: { x: Movement; m: MovementsState }) {
  const { toast, sel, setSel, setFinishingId, setQuestion, reload } = m;
  return (
    <tr>
      <td>
        {x.completedAt ? (
          <input
            type="checkbox"
            checked={sel.has(x.id)}
            onChange={(e) =>
              setSel((s) => {
                const k = new Set(s);
                if (e.target.checked) k.add(x.id);
                else k.delete(x.id);
                return k;
              })
            }
          />
        ) : null}
      </td>
      <td>
        <b>{x.code}</b>
        <br />
        <span className={"tag" + statusColor(x.status)}>
          {movementTypeLabel(x.type)} · {movementStatusLabel(x.status).replace("_", " ")}
        </span>
      </td>
      <td>
        {x.name}
        {x.badge ? (
          <>
            {" "}
            <small className="muted">· {x.badge}</small>
          </>
        ) : null}
        {x.type === "TRANSFER" ? (
          <>
            <br />
            <small className="muted">
              {x.warehouse} → {x.destinationWarehouse}
            </small>
          </>
        ) : null}
      </td>
      <td>
        <small>{x.items}</small>
      </td>
      <td>{formatDateTimeBr(x.completedAt || x.createdAt)}</td>
      <td>{x.faceSimilarity != null ? x.faceSimilarity + "%" : "—"}</td>
      <td style={{ whiteSpace: "nowrap" }}>
        {x.completedAt ? (
          <button
            className="btn ghost mini"
            onClick={() => openTerm(x.id).catch((e: unknown) => toast(errorText(e), "erro"))}
          >
            <i className="ti ti-file-type-pdf" /> Termo
          </button>
        ) : null}{" "}
        {x.status === "PENDING" ? (
          <>
            <button className="btn ghost mini" onClick={() => setFinishingId(x.id)}>
              <i className="ti ti-camera" /> Concluir
            </button>
            <button
              className="btn ghost mini"
              title="Cancelar"
              onClick={() =>
                setQuestion({
                  title: "Cancelar",
                  text: "Cancelar este movimento pendente?",
                  ok: "Cancelar movimento",
                  danger: true,
                  action: () =>
                    ppeService
                      .cancelMovement(x.id)
                      .then(reload)
                      .catch((e: unknown) => toast(errorText(e), "erro")),
                })
              }
            >
              <i className="ti ti-x" />
            </button>
          </>
        ) : null}{" "}
        {x.status === "IN_TRANSIT" ? (
          <button
            className="btn ghost mini"
            onClick={() =>
              ppeService
                .completeMovement(x.id, {})
                .then((r) => {
                  toast(r.message ?? "Chegada confirmada.");
                  reload();
                })
                .catch((e: unknown) => toast(errorText(e), "erro"))
            }
          >
            <i className="ti ti-map-pin-check" /> Chegou
          </button>
        ) : null}
      </td>
    </tr>
  );
}
