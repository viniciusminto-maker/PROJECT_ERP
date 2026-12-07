/* Rotinas › Exportar para a folha (mesmas rotas do painel atual) */
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import { companyName } from "../../utils/routines/format";
import { usePayroll } from "./usePayroll";

/* ================= EXPORTAR PARA A FOLHA ================= */
export function Payroll() {
  const {
    companies,
    error,
    pref,
    setCompany,
    setRef,
    preview,
    msg,
    busy,
    allOption,
    effectiveCompany,
    effectiveRef,
    change,
    viewPreview,
    generate,
    badgeId,
  } = usePayroll();
  return (
    <>
      <PageHeader
        title="Exportar para a folha"
        text="Gera o arquivo para o sistema de folha de pagamento com os eventos do período de apuração (os mesmos valores do relatório de Fechamento)"
      />
      <Notice text={error} />
      <div className="panel-card">
        <div className="fgrid">
          <Field label="Empresa">
            <select value={effectiveCompany} onChange={(e) => setCompany(e.target.value)}>
              {allOption ? <option value="">Todas as empresas</option> : null}
              {(companies ?? []).map((x) => (
                <option key={x.id} value={String(x.id)}>
                  {companyName(x)}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Data dentro do período">
            <input type="date" value={effectiveRef} onChange={(e) => setRef(e.target.value)} />
          </Field>
          <Field label="Arquivo">
            <select value={pref.formato} onChange={(e) => change({ formato: e.target.value })}>
              <option value="csv">CSV (planilha, separado por ;)</option>
              <option value="txt">TXT em posições fixas</option>
            </select>
          </Field>
          <Field label="Horas">
            <select value={pref.horas} onChange={(e) => change({ horas: e.target.value })}>
              <option value="decimal">Decimais (8,50)</option>
              <option value="hhmm">Horas e minutos (08:30)</option>
            </select>
          </Field>
          <Field label="Identificar o colaborador por">
            <select value={pref.id} onChange={(e) => change({ id: e.target.value })}>
              <option value="folha">Número da Folha</option>
              <option value="cracha">Crachá</option>
            </select>
          </Field>
          <Field label="Codificação">
            <select
              value={pref.codificacao}
              onChange={(e) => change({ codificacao: e.target.value })}
            >
              <option value="ansi">ANSI / Windows-1252 (padrão das folhas)</option>
              <option value="utf8">UTF-8</option>
            </select>
          </Field>
        </div>
        <label className="ck" style={{ marginTop: 8 }}>
          <input
            type="checkbox"
            checked={pref.desligados}
            onChange={(e) => change({ desligados: e.target.checked })}
          />{" "}
          Incluir desligados no período
        </label>
        <label className="ck">
          <input
            type="checkbox"
            checked={pref.cabecalho}
            onChange={(e) => change({ cabecalho: e.target.checked })}
          />{" "}
          CSV com linha de cabeçalho
        </label>
        <div className="aviso info" style={{ marginTop: 10 }}>
          <i className="ti ti-info-circle" />
          <span>
            Vão para o arquivo os <b>eventos de resumo marcados "vai para a folha"</b> (Cadastros ›
            Eventos), com o código do evento de resumo. Feche o período antes de exportar para os
            valores não mudarem. TXT: identificação (15) + evento (5) + quantidade (11, 2 casas sem
            vírgula; horas em HHMM se escolhido) + tipo (H horas, D dias, V valor).
          </span>
        </div>
        <div style={{ marginTop: 12, display: "flex", gap: 8, flexWrap: "wrap" }}>
          <button className="btn ghost" disabled={busy} onClick={viewPreview}>
            <i className="ti ti-eye" /> Prévia
          </button>
          <button className="btn primary" disabled={busy} onClick={generate}>
            <i className="ti ti-download" /> Gerar arquivo
          </button>
        </div>
        {msg ? (
          <div className="aviso" style={{ marginTop: 12 }}>
            <i className="ti ti-alert-triangle" />
            <span>{msg}</span>
          </div>
        ) : null}
        {preview ? (
          <div style={{ marginTop: 12 }}>
            {preview.period?.start ? (
              <p style={{ margin: "0 0 8px" }}>
                Período de apuração: <b>{formatDateBr(preview.period.start)}</b> a{" "}
                <b>{formatDateBr(preview.period.end ?? "")}</b> · {preview.employees}{" "}
                colaborador(es) · {preview.lines.length} linha(s)
              </p>
            ) : null}
            {preview.lines.length ? (
              <div style={{ maxHeight: 420, overflow: "auto" }}>
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{badgeId ? "Crachá" : "Folha"}</th>
                      <th>Colaborador</th>
                      <th>Evento</th>
                      <th>Descrição</th>
                      <th style={{ textAlign: "right" }}>Quantidade</th>
                      <th>Tipo</th>
                    </tr>
                  </thead>
                  <tbody>
                    {preview.lines.map((l, i) => (
                      <tr key={i}>
                        <td>{badgeId ? l.badge : l.payrollCode}</td>
                        <td>{l.name}</td>
                        <td>{l.code}</td>
                        <td>{l.description}</td>
                        <td style={{ textAlign: "right", fontVariantNumeric: "tabular-nums" }}>
                          {l.quantity}
                        </td>
                        <td>{l.type === "H" ? "horas" : l.type === "D" ? "dias" : "valor"}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : preview.payrollEvents === 0 ? (
              <div className="aviso warn">
                <i className="ti ti-alert-triangle" />
                <span>
                  <b>Nenhum evento está marcado "vai para a folha".</b> Em{" "}
                  <b>Cadastros → Eventos</b>, abra um evento, clique no lápis do{" "}
                  <b>Evento de resumo / folha</b> e marque <b>Vai para a folha</b> nos que a folha
                  deve receber (horas extras, faltas, atrasos, adicional noturno, DSR…).
                </span>
              </div>
            ) : (
              <div className="aviso info">
                <span>Nenhum evento marcado "vai para a folha" com valor neste período.</span>
              </div>
            )}
            {preview.withoutId?.length ? (
              <div className="aviso warn" style={{ marginTop: 10 }}>
                <i className="ti ti-alert-triangle" />
                <span>
                  <b>
                    {preview.withoutId.length} colaborador(es) sem{" "}
                    {badgeId ? "crachá" : "número de Folha"}
                  </b>{" "}
                  ficaram fora do arquivo:{" "}
                  {preview.withoutId
                    .slice(0, 15)
                    .map((x) => x.name)
                    .join(", ")}
                  {preview.withoutId.length > 15 ? "…" : ""}. Preencha no cadastro e exporte de
                  novo.
                </span>
              </div>
            ) : null}
          </div>
        ) : null}
      </div>
    </>
  );
}
