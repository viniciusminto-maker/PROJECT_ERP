/* Rotinas › Importar AFD (mesmas rotas do painel atual) */
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import { Process } from "./shared";
import { useImportAfd, type AfdSummary } from "./useImportAfd";

/* ================= IMPORTAR AFD ================= */
export function ImportAfd() {
  const {
    fileObj,
    startingFrom,
    setStartingFrom,
    calculate,
    setCalculate,
    setSummary,
    error,
    job,
    busy,
    choose,
    verify,
    importFile,
    r,
  } = useImportAfd();
  return (
    <>
      <PageHeader
        title="Importar AFD"
        text="Arquivo do relógio de ponto (Portaria 1510 ou 671): grava as marcações e leva para cada colaborador pelo PIS/CPF"
      />
      <div className="panel-card">
        <div className="fgrid">
          <Field label="Arquivo AFD (.txt)">
            <input
              type="file"
              style={{ height: "auto", padding: "6px 12px" }}
              accept=".txt,.afd,text/plain"
              onChange={(e) => void choose(e.target.files?.[0])}
            />
          </Field>
          <Field label="Importar a partir de (opcional)">
            <input
              type="date"
              value={startingFrom}
              onChange={(e) => {
                setStartingFrom(e.target.value);
                setSummary(null);
              }}
            />
          </Field>
          <div className="f" style={{ justifyContent: "flex-end" }}>
            <label className="ck">
              <input
                type="checkbox"
                checked={calculate}
                onChange={(e) => setCalculate(e.target.checked)}
              />{" "}
              Recalcular os dias importados
            </label>
          </div>
        </div>
        <div className="aviso info" style={{ marginTop: 10 }}>
          <i className="ti ti-info-circle" />
          <span>
            Marcações já importadas (mesmo relógio e NSR) não entram de novo; dias futuros são
            ignorados. Marcações de PIS/CPF sem cadastro ficam guardadas e entram quando o cadastro
            for corrigido.
          </span>
        </div>
        <div style={{ marginTop: 12 }}>
          <button className="btn primary" disabled={busy || !fileObj} onClick={verify}>
            <i className="ti ti-file-search" /> Conferir arquivo
          </button>
        </div>
        {error ? (
          <div className="aviso" style={{ marginTop: 12 }}>
            <i className="ti ti-alert-triangle" />
            <span>{error}</span>
          </div>
        ) : null}
        {r ? (
          <div style={{ marginTop: 12 }}>
            <AfdSummaryTable r={r} />
            {r.newPunches ? (
              <div style={{ marginTop: 12 }}>
                <button className="btn primary" disabled={busy || !!job} onClick={importFile}>
                  <i className="ti ti-file-import" /> Importar {r.newPunches} marcação(ões)
                </button>
              </div>
            ) : (
              <div className="aviso info" style={{ marginTop: 10 }}>
                <i className="ti ti-info-circle" />
                <span>Nada novo para importar.</span>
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
    </>
  );
}

/** resumo da conferência do arquivo */
function AfdSummaryTable({ r }: { r: AfdSummary }) {
  return (
    <table className="data-table">
      <tbody>
        <tr>
          <td>Relógio (nº REP)</td>
          <td>
            <b>{r.serial}</b> · {r.layout}
          </td>
        </tr>
        <tr>
          <td>Empregador</td>
          <td>
            {r.companyName} {r.cnpj ? "· " + r.cnpj : ""}
          </td>
        </tr>
        <tr>
          <td>Marcações no arquivo</td>
          <td>
            {r.read}
            {r.ignored ? ` (${r.ignored} linha(s) ilegível(is) ignorada(s))` : ""}
          </td>
        </tr>
        <tr>
          <td>Já importadas antes</td>
          <td>{r.alreadyImported}</td>
        </tr>
        {r.beforeCutoff ? (
          <tr>
            <td>Antes da data escolhida</td>
            <td>{r.beforeCutoff} (não entram)</td>
          </tr>
        ) : null}
        {r.future ? (
          <tr>
            <td>Datas futuras</td>
            <td>{r.future} (não entram)</td>
          </tr>
        ) : null}
        <tr>
          <td>
            <b>Novas para importar</b>
          </td>
          <td>
            <b>{r.newPunches}</b>
            {r.from ? ` · ${formatDateBr(r.from)} a ${formatDateBr(r.to ?? "")}` : ""}
          </td>
        </tr>
        <tr>
          <td>Sem colaborador com esse PIS/CPF</td>
          <td>{r.withoutEmployee}</td>
        </tr>
      </tbody>
    </table>
  );
}
