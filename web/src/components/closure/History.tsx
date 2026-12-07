/* ---------- aba Histórico: períodos fechados de cada empresa, com Reabrir (só consulta) ---------- */
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { formatDateBr, formatDateTimeBr } from "../../utils/format";
import type { Question } from "../timesheet/Dialogs";
import { companyName } from "../../utils/closure/companies";
import { useHistory } from "./useHistory";
import type { AlertMsg, Company, HistoryItem, Period } from "./types";

function HistoryTable({
  items,
  runs,
  onReopen,
}: {
  items: HistoryItem[];
  runs: boolean;
  onReopen: (x: HistoryItem) => void;
}) {
  return (
    <div className="fp-hist">
      <table>
        <thead>
          <tr>
            <th>Período</th>
            <th>Colaboradores</th>
            <th>Banco de horas</th>
            <th>Fechado em</th>
            <th>Situação</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {items.map((x, i) => (
            <tr key={i} className={x.open ? "atual" : undefined}>
              <td>
                <b>
                  {formatDateBr(x.start)} a {formatDateBr(x.end)}
                </b>
              </td>
              <td>{x.employees}</td>
              <td>
                {x.bankEmployees ? `${x.bankEmployees} transferido(s)` : "—"}
                {x.settled ? (
                  <>
                    {" "}
                    <span className="tag laranja">quitado</span>
                  </>
                ) : null}
              </td>
              <td>
                {formatDateTimeBr(x.closedAt || x.savedAt) || "—"}
                {x.source === "legacy" ? (
                  <>
                    {" "}
                    <small>(sistema anterior)</small>
                  </>
                ) : null}
              </td>
              <td>
                {x.open ? (
                  <span className="tag laranja">reaberto (consulta)</span>
                ) : (
                  <span className="tag verde">fechado</span>
                )}
              </td>
              <td style={{ textAlign: "right" }}>
                {x.open ? null : (
                  <button className="btn ghost" disabled={runs} onClick={() => onReopen(x)}>
                    <i className="ti ti-lock-open" /> Reabrir
                  </button>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function History({
  companies,
  onBack,
  onChanged,
  onAlert,
  onQuestion,
}: {
  companies: Company[];
  onBack: (e: Company, current: Period, natural: Period) => void;
  onChanged: () => void;
  onAlert: (a: AlertMsg) => void;
  onQuestion: (p: Question) => void;
}) {
  const { companyId, setCompany, h, error, e, reopen } = useHistory({
    companies,
    onChanged,
    onAlert,
    onQuestion,
  });
  if (!e) return <div className="empty-state">Nenhuma empresa.</div>;
  const runs = e.job?.status === "running";
  return (
    <>
      <div className="fgrid" style={{ maxWidth: 520, marginBottom: 12 }}>
        <Field label="Empresa">
          <select value={String(companyId)} onChange={(x) => setCompany(Number(x.target.value))}>
            {companies.map((x) => (
              <option key={x.id} value={String(x.id)}>
                {companyName(x)}
              </option>
            ))}
          </select>
        </Field>
      </div>
      <Notice type="warn" text={error} />
      {h ? (
        <>
          <div className="fp-hist-topo">
            <span>
              Período aberto agora:{" "}
              <b>
                {formatDateBr(h.company.start)} a {formatDateBr(h.company.end)}
              </b>
            </span>
            {h.reopened ? (
              <>
                <span className="tag laranja">
                  <i className="ti ti-eye" /> reaberto para consulta
                </span>
                <button className="btn ghost" onClick={() => onBack(e, h.company, h.natural)}>
                  <i className="ti ti-arrow-forward-up" /> Voltar ao período aberto (
                  {formatDateBr(h.natural.start)} a {formatDateBr(h.natural.end)})
                </button>
              </>
            ) : null}
          </div>
          {h.items.length ? (
            <HistoryTable items={h.items} runs={runs} onReopen={reopen} />
          ) : (
            <div className="empty-state">Nenhum fechamento registrado para esta empresa.</div>
          )}
        </>
      ) : !error ? (
        <div className="empty-state">Carregando…</div>
      ) : null}
    </>
  );
}
