/* Cartão de uma empresa na aba "Períodos abertos" */
import { formatDateBr } from "../../utils/format";
import { progress } from "../../utils/closure/rules";
import { companyName } from "../../utils/closure/companies";
import type { Company, Job, Period } from "./types";

function CardActions({
  e,
  runs,
  onClose,
  onHourBank,
  onUndo,
  onPeriod,
  onBack,
  onPrevious,
}: {
  e: Company;
  runs: boolean;
  onClose: () => void;
  onHourBank: () => void;
  onUndo: () => void;
  onPeriod: () => void;
  onBack: (e: Company, current: Period, natural: Period) => void;
  onPrevious: () => void;
}) {
  return (
    <div className="fp-acoes">
      <button className="btn primary" disabled={runs} onClick={onClose}>
        <i className="ti ti-lock" /> Fechar período
      </button>
      <button className="btn ghost" disabled={runs} onClick={onHourBank}>
        <i className="ti ti-building-bank" /> Banco de horas
      </button>
      <button
        className="btn ghost"
        disabled={runs}
        onClick={onUndo}
        title="Tira a quitação automática (pagamento/desconto) de um mês"
      >
        <i className="ti ti-arrow-back-up" /> Desfazer quitação
      </button>
      <button
        className="btn ghost"
        disabled={runs}
        onClick={onPeriod}
        title="Muda as datas do período aberto"
      >
        <i className="ti ti-calendar-cog" /> Alterar período
      </button>
      {e.reopened ? (
        <button
          className="btn ghost"
          disabled={runs}
          onClick={() => onBack(e, e, e.natural)}
          title="Sem recalcular nada"
        >
          <i className="ti ti-arrow-forward-up" /> Voltar ao período aberto (
          {formatDateBr(e.natural.start)} a {formatDateBr(e.natural.end)})
        </button>
      ) : null}
      <button
        className="btn ghost"
        disabled={runs}
        onClick={onPrevious}
        title={`Volta para ${formatDateBr(e.previous.start)} a ${formatDateBr(e.previous.end)}`}
      >
        <i className="ti ti-lock-open" /> Abrir período anterior
      </button>
    </div>
  );
}

export function CompanyCard({
  e,
  job,
  multiple,
  selected,
  onSelect,
  onClose,
  onHourBank,
  onUndo,
  onPeriod,
  onBack,
  onPrevious,
}: {
  e: Company;
  job: Job | null;
  multiple: boolean;
  selected: boolean;
  onSelect: (checked: boolean) => void;
  onClose: () => void;
  onHourBank: () => void;
  onUndo: () => void;
  onPeriod: () => void;
  onBack: (e: Company, current: Period, natural: Period) => void;
  onPrevious: () => void;
}) {
  const j = job;
  const runs = e.job?.status === "running";
  return (
    <div className={"fp-card" + (e.expired ? " vencido" : "")}>
      <div className="fp-cab">
        {multiple ? (
          <input
            type="checkbox"
            className="fp-sel"
            title="Incluir no fechamento em lote"
            disabled={runs}
            checked={selected}
            aria-label={"Incluir " + e.name + " no fechamento em lote"}
            onChange={(ev) => onSelect(ev.target.checked)}
          />
        ) : null}
        <div style={{ flex: 1 }}>
          <b>{companyName(e)}</b>
          <small>{e.activeEmployees} colaborador(es) ativo(s)</small>
        </div>
        {e.reopened ? (
          <span className="tag laranja">
            <i className="ti ti-eye" /> reaberto para consulta
          </span>
        ) : e.expired ? (
          <span className="tag laranja">
            <i className="ti ti-alert-triangle" /> período vencido: feche para começar o próximo
          </span>
        ) : (
          <span className="tag verde">período aberto</span>
        )}
      </div>
      <div className="fp-periodo">
        <span>Período atual</span>
        <b>
          {formatDateBr(e.start)} a {formatDateBr(e.end)}
        </b>
        <small>
          próximo: {formatDateBr(e.next.start)} a {formatDateBr(e.next.end)}
        </small>
      </div>
      {j ? (
        <div className="fp-prog">
          <div className="barra">
            <i style={{ width: progress(j.done, j.total) + "%" }} />
          </div>
          <small>
            {runs && j.total ? `${j.done ?? 0}/${j.total} · ` : ""}
            {j.message}
          </small>
        </div>
      ) : null}
      <CardActions
        e={e}
        runs={runs}
        onClose={onClose}
        onHourBank={onHourBank}
        onUndo={onUndo}
        onPeriod={onPeriod}
        onBack={onBack}
        onPrevious={onPrevious}
      />
      {j?.errors?.length ? (
        <details className="fp-erros">
          <summary>{j.errors.length} colaborador(es) com erro no último processamento</summary>
          {j.errors.map((x, i) => (
            <div key={i}>
              {x.name}: {x.error}
            </div>
          ))}
        </details>
      ) : null}
    </div>
  );
}
