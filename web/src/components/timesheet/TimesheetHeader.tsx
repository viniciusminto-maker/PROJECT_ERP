/* topo do tratamento: colaborador, navegação, cadastro e período */
import { Link } from "react-router";
import { Field } from "../common/Field";
import type { Employee } from "../../model/timesheet";

export function TimesheetHeader({
  c,
  idx,
  count,
  pk,
  photo,
  start,
  end,
  onStart,
  onEnd,
  onNavigate,
  onSearch,
  onCompanyPeriod,
  onLoad,
}: {
  c: Employee | undefined;
  idx: number;
  count: number;
  pk: number;
  photo: { pk: number; url: string } | null;
  start: string;
  end: string;
  onStart: (v: string) => void;
  onEnd: (v: string) => void;
  onNavigate: (d: number) => void;
  onSearch: () => void;
  onCompanyPeriod: () => void;
  onLoad: () => void;
}) {
  return (
    <div className="tr-topo">
      <span className="titulo">Ponto</span>
      <div className="tr-avatar">
        {photo && photo.pk === pk ? <img src={photo.url} alt="" /> : <i className="ti ti-user" />}
      </div>
      <button
        className="tr-nav"
        onClick={() => onNavigate(-1)}
        disabled={idx <= 0}
        title="Colaborador anterior (Alt + ←)"
        aria-label="Colaborador anterior"
      >
        <i className="ti ti-chevron-left" />
      </button>
      <div className="tr-nome">
        <b>{c?.name ?? "Escolha um colaborador"}</b>
        <small>
          {c
            ? `${idx + 1} de ${count} colaboradores · crachá ${c.badge ?? ""}${c.company ? " · " + c.company : ""}`
            : "—"}
        </small>
      </div>
      <button
        className="tr-nav"
        onClick={() => onNavigate(1)}
        disabled={idx >= count - 1}
        title="Próximo colaborador (Alt + →)"
        aria-label="Próximo colaborador"
      >
        <i className="ti ti-chevron-right" />
      </button>
      <button className="btn ghost" onClick={onSearch} disabled={!count}>
        <i className="ti ti-search" /> Buscar outros
      </button>
      {c ? (
        <Link
          className="btn ghost"
          to={`/persons/${c.id}`}
          title="Abrir o cadastro deste colaborador (dados, jornada, férias...)"
        >
          <i className="ti ti-id" /> Cadastro
        </Link>
      ) : (
        <button className="btn ghost" disabled>
          <i className="ti ti-id" /> Cadastro
        </button>
      )}
      <div className="periodo">
        <Field label="De">
          <input type="date" value={start} onChange={(e) => onStart(e.target.value)} />
        </Field>
        <Field label="Até">
          <input type="date" value={end} onChange={(e) => onEnd(e.target.value)} />
        </Field>
        <button
          className="btn ghost"
          title="Voltar ao período de apuração da empresa"
          disabled={!c}
          onClick={onCompanyPeriod}
        >
          <i className="ti ti-calendar-event" /> Período da empresa
        </button>
        <button className="btn primary" disabled={!c} onClick={onLoad}>
          <i className="ti ti-refresh" /> Carregar
        </button>
      </div>
    </div>
  );
}
