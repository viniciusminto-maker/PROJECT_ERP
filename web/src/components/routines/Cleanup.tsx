/* Rotinas › Limpeza de dias (mesmas rotas do painel atual) */
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { companyName } from "../../utils/routines/format";
import { Modal } from "../common/Modal";
import { ChoosePersons, Process } from "./shared";
import { useCleanup } from "./useCleanup";

/* ================= LIMPEZA DE DIAS ================= */
export function Cleanup() {
  const {
    companies,
    error,
    mode,
    setMode,
    setCompany,
    from,
    setFrom,
    until,
    setUntil,
    persons,
    setPersons,
    choosing,
    setChoosing,
    account,
    confirmOpen,
    setConfirmOpen,
    text,
    setText,
    job,
    accountError,
    allOption,
    effectiveCompany,
    description,
    clear,
    countItems,
    erase,
    choosePersons,
  } = useCleanup();
  return (
    <>
      <PageHeader
        title="Limpeza de dias"
        text="Apaga de vez tudo dos dias escolhidos (somente usuário master)"
      />
      <Notice text={error} />
      <div className="panel-card">
        <div style={{ display: "flex", gap: 18, flexWrap: "wrap", marginBottom: 10 }}>
          <label className="ck">
            <input
              type="radio"
              name="rot-modo"
              checked={mode === "days"}
              onChange={() => {
                setMode("days");
                clear();
              }}
            />{" "}
            <span>
              <b>Dias</b> — apaga tudo de uma data até outra
            </span>
          </label>
          <label className="ck">
            <input
              type="radio"
              name="rot-modo"
              checked={mode === "admission"}
              onChange={() => {
                setMode("admission");
                clear();
              }}
            />{" "}
            <span>
              <b>Antes da admissão</b> — apaga tudo anterior à admissão de cada colaborador (como no
              legado)
            </span>
          </label>
        </div>
        <div className="fgrid">
          <Field label="Empresa">
            <select
              value={effectiveCompany}
              onChange={(e) => {
                setCompany(e.target.value);
                setPersons(null);
                clear();
              }}
            >
              {allOption ? <option value="">Todas as empresas</option> : null}
              {(companies ?? []).map((x) => (
                <option key={x.id} value={String(x.id)}>
                  {companyName(x)}
                </option>
              ))}
            </select>
          </Field>
          {mode === "days" ? (
            <Field label="De (vazio = desde o começo)">
              <input
                type="date"
                value={from}
                onChange={(e) => {
                  setFrom(e.target.value);
                  clear();
                }}
              />
            </Field>
          ) : null}
          {mode === "days" ? (
            <Field label="Até">
              <input
                type="date"
                value={until}
                onChange={(e) => {
                  setUntil(e.target.value);
                  clear();
                }}
              />
            </Field>
          ) : null}
          <Field label="Quem">
            <select
              value={persons ? "escolher" : "todos"}
              onChange={(e) => void choosePersons(e.target.value)}
            >
              <option value="todos">Todos da empresa</option>
              <option value="escolher">
                {persons
                  ? `${persons.length} colaborador(es) escolhido(s)`
                  : "Escolher colaboradores…"}
              </option>
            </select>
          </Field>
        </div>
        <div className="aviso" style={{ marginTop: 10 }}>
          <i className="ti ti-alert-triangle" />
          <span>
            Apaga <b>DE VEZ</b>, sem volta: marcações e abertura do dia, eventos, abonos,
            lançamentos, banco de horas, resumo do fechamento e locais. Só fica o registro legal do
            REP-P (AFD do app/navegador), que a lei não deixa apagar.
          </span>
        </div>
        <div style={{ marginTop: 12 }}>
          <button className="btn ghost" onClick={countItems}>
            <i className="ti ti-list-numbers" /> Ver quanto será apagado
          </button>
        </div>
        {accountError ? (
          <div className="aviso" style={{ marginTop: 12 }}>
            <i className="ti ti-alert-triangle" />
            <span>{accountError}</span>
          </div>
        ) : null}
        {account ? (
          <div style={{ marginTop: 12 }}>
            <table className="data-table">
              <tbody>
                {account.items
                  .filter((x) => x.rows)
                  .map((x) => (
                    <tr key={x.label}>
                      <td>{x.label}</td>
                      <td style={{ textAlign: "right" }}>
                        <b>{x.rows.toLocaleString("pt-BR")}</b>
                      </td>
                    </tr>
                  ))}
                <tr>
                  <td>
                    <b>Total {description}</b>
                  </td>
                  <td style={{ textAlign: "right" }}>
                    <b>{account.total.toLocaleString("pt-BR")}</b>
                  </td>
                </tr>
              </tbody>
            </table>
            {account.total ? (
              <div style={{ marginTop: 12 }}>
                <button
                  className="btn perigo"
                  disabled={!!job}
                  onClick={() => {
                    setText("");
                    setConfirmOpen(true);
                  }}
                >
                  <i className="ti ti-trash" /> Apagar {account.total.toLocaleString("pt-BR")}{" "}
                  registro(s)
                </button>
              </div>
            ) : (
              <div className="aviso info" style={{ marginTop: 10 }}>
                <i className="ti ti-info-circle" />
                <span>Nada a apagar.</span>
              </div>
            )}
          </div>
        ) : null}
        {job ? (
          <div style={{ marginTop: 12 }}>
            <Process key={String(job.id)} job={job} />
          </div>
        ) : null}
      </div>
      {choosing ? (
        <ChoosePersons
          title="Escolher colaboradores"
          ok="Usar os marcados"
          list={choosing}
          onCancel={() => setChoosing(null)}
          onChoose={(pks) => {
            setChoosing(null);
            setPersons(pks);
          }}
        />
      ) : null}
      <Modal
        title="Apagar de vez"
        isOpen={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        width={640}
        footer={
          <>
            <button className="btn ghost" onClick={() => setConfirmOpen(false)}>
              Cancelar
            </button>
            <button className="btn perigo" disabled={text !== "LIMPAR"} onClick={erase}>
              Apagar de vez
            </button>
          </>
        }
      >
        <div style={{ fontSize: 13.5, color: "var(--text-fg)", lineHeight: 1.5 }}>
          Vai apagar <b>{account?.total.toLocaleString("pt-BR")}</b> registro(s) {description}.{" "}
          <b>Não tem volta.</b>
          <br />
          <br />
          <Field
            label={
              <>
                Digite <b>LIMPAR</b> para confirmar
              </>
            }
          >
            <input
              value={text}
              autoComplete="off"
              onChange={(e) => setText(e.target.value)}
              autoFocus
            />
          </Field>
        </div>
      </Modal>
    </>
  );
}
