import { Field } from "../common/Field";
import type { Question } from "../timesheet/Dialogs";
import type { Base, Job } from "./types";
import { jobClass } from "../../utils/tenants/format";
import { OriginSelect } from "./OriginSelect";
import { useNewTenant } from "./useNewTenant";

/* ---------- nova base ---------- */
export function NewTenant({
  onCreatedItem,
  onSignIn,
  onUser,
  setQuestion,
}: {
  onCreatedItem: () => void;
  onSignIn: (id: string) => void;
  onUser: (b: Base) => void;
  setQuestion: (p: Question) => void;
}) {
  const {
    v,
    setV,
    wasEdited,
    setWasEdited,
    orig,
    doSearch,
    job,
    error,
    running,
    created,
    changeLabel,
    changeId,
    changeContent,
    create,
  } = useNewTenant(onCreatedItem, setQuestion);
  return (
    <div className="panel-card">
      <h3>
        <i className="ti ti-database-plus" /> Nova base
      </h3>
      <div className="adm-form">
        <Field label="Nome do cliente" style={{ flex: "2 1 240px" }}>
          <input
            value={v.label}
            placeholder="ex.: Metalúrgica Silva"
            onChange={(e) => changeLabel(e.target.value)}
          />
        </Field>
        <Field label="Identificador">
          <input
            value={v.id}
            placeholder="metalurgica_silva"
            onChange={(e) => changeId(e.target.value)}
          />
        </Field>
        <Field label="Schema no banco">
          <input
            value={v.schema}
            placeholder="projecterp_metalurgica_silva"
            onChange={(e) => {
              setWasEdited({ ...wasEdited, schema: true });
              setV({ ...v, schema: e.target.value });
            }}
          />
        </Field>
        <Field label="Conteúdo">
          <select value={v.conteudo} onChange={(e) => changeContent(e.target.value)}>
            <option value="exemplo">Configuração + dados de exemplo</option>
            <option value="vazia">Só a configuração (sem exemplo)</option>
            <option value="saturno">Importar TUDO do Saturno (SQL Server)</option>
          </select>
        </Field>
        <button className="btn primary" disabled={running} onClick={create}>
          <i className="ti ti-database-plus" /> Criar base
        </button>
      </div>
      {v.conteudo === "saturno" ? (
        <div className="adm-form">
          <Field label="Servidor do SQL Server">
            <input
              value={v.servidor}
              placeholder="localhost (esta máquina)"
              onChange={(e) => setV({ ...v, servidor: e.target.value })}
            />
          </Field>
          <Field label="Banco do Saturno a migrar" style={{ flex: "2 1 240px" }}>
            <OriginSelect
              orig={orig}
              value={v.origem}
              onChange={(origin) => setV({ ...v, origem: origin })}
            />
          </Field>
          <button
            className="btn ghost"
            title="Buscar os bancos deste servidor"
            onClick={() => void doSearch(v.servidor.trim())}
          >
            <i className="ti ti-refresh" /> Buscar bancos
          </button>
        </div>
      ) : null}
      {error ? (
        <div className="aviso">
          <i className="ti ti-alert-circle" />
          <span>{error}</span>
        </div>
      ) : null}
      {job ? <JobPanel job={job} created={created} onSignIn={onSignIn} onUser={onUser} /> : null}
    </div>
  );
}

/** andamento da criação da base (etapas, avisos e próximos passos) */
function JobPanel({
  job,
  created,
  onSignIn,
  onUser,
}: {
  job: Job;
  created: { id: string; label: string } | null;
  onSignIn: (id: string) => void;
  onUser: (b: Base) => void;
}) {
  return (
    <div className={"adm-job " + jobClass(job.status)}>
      <b>
        {job.status === "running" ? (
          <>
            <i className="ti ti-loader-2" />{" "}
          </>
        ) : job.status === "done" ? (
          "✅ "
        ) : (
          "❌ "
        )}
        {job.stage}
      </b>
      <ol>
        {job.steps.map((p, i) => (
          <li key={i}>
            {p.text} <small>{(p.atMs / 1000).toFixed(1)}s</small>
          </li>
        ))}
      </ol>
      {(job.warnings ?? []).map((a, i) => (
        <div key={i} className="aviso">
          <i className="ti ti-alert-triangle" />
          <span>{a}</span>
        </div>
      ))}
      {job.status === "done" && created ? (
        <div style={{ display: "flex", gap: 8, marginTop: 8 }}>
          <button className="btn primary" onClick={() => onSignIn(created.id)}>
            <i className="ti ti-login-2" /> Entrar na base
          </button>
          <button className="btn ghost" onClick={() => onUser(created)}>
            <i className="ti ti-user-plus" /> Criar usuário para o cliente
          </button>
        </div>
      ) : null}
    </div>
  );
}
