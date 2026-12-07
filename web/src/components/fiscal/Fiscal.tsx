/*
 * Fiscais (Portaria 671): AEJ e AFD. Mesmas rotas do painel atual (src/js/fiscal.js):
 *   - AFD do ESTABELECIMENTO (REP-P: app + navegador juntos, NSR 1 até o último), gravado com os bytes exatos que a
 *     API devolve (ISO-8859-1, os mesmos da assinatura .p7s); relógios físicos: AFD reconstruído por aparelho;
 *   - AEJ em UTF-8; os dois saem com a assinatura CAdES (.p7s) do certificado ICP-Brasil do servidor, quando houver.
 */
import { Navigate, useParams } from "react-router";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import { companyPeriod } from "../../utils/fiscal/files";
import "../../assets/styles/report.css";
import { useFiscal } from "./useFiscal";
import { PersonPicker, RepConfig, PhysicalReps } from "./FiscalParts";
import { FiscalOutput } from "./FiscalOutput";

export function FiscalRoute() {
  const { tipo: type } = useParams();
  if (type !== "aej" && type !== "afd") return <Navigate to="/fiscal/afd" replace />;
  return <Fiscal key={type} aej={type === "aej"} />;
}

function Fiscal({ aej }: { aej: boolean }) {
  const {
    F,
    cfg,
    setCfg,
    cert,
    error,
    company,
    start,
    setStart,
    end,
    setEnd,
    sel,
    setSel,
    search,
    setSearch,
    isOpen,
    setIsOpen,
    generating,
    output,
    box,
    repp,
    physical,
    persons,
    switchCompany,
    generate,
    generateMain,
    saveCfg,
  } = useFiscal(aej);
  const title = aej ? "AEJ – Arquivo Eletrônico de Jornada" : "AFD – Arquivo Fonte de Dados";
  const text = aej
    ? "Jornadas, marcações, ausências e banco de horas no leiaute da Portaria 671 (gerado pelas regras originais)."
    : "Leiaute 004 da Portaria 671. REP-P (app e navegador): um AFD por estabelecimento (CNPJ/CPF), NSR único e sem lacunas, registros exatamente como gravados.";
  if (error)
    return (
      <>
        <PageHeader title={title} text={text} />
        <Notice type="warn" text={error} />
      </>
    );
  if (!F)
    return (
      <>
        <PageHeader title={title} text={text} />
        <div className="empty-state">Carregando…</div>
      </>
    );
  const j = output?.ok;
  const rows = j ? j.content.split("\r\n") : [];

  return (
    <>
      <PageHeader title={title} text={text} />
      <div className="rel-filtros">
        <div className="linha">
          <Field label="Empresa *">
            <select value={company} onChange={(e) => switchCompany(e.target.value)}>
              {F.companies.map((x) => (
                <option key={x.id} value={String(x.id)}>
                  {x.code} – {x.description}
                </option>
              ))}
            </select>
          </Field>
          {aej ? (
            <PersonPicker
              isOpen={isOpen}
              setIsOpen={setIsOpen}
              box={box}
              sel={sel}
              setSel={setSel}
              search={search}
              setSearch={setSearch}
              persons={persons}
            />
          ) : (
            <>
              <div className="f" style={{ flex: "3 1 360px" }}>
                <label>Registros do estabelecimento</label>
                <div style={{ padding: "10px 0", color: "var(--text-muted-fg)" }}>
                  {repp && !repp.records ? (
                    "Nenhum registro ainda (a sequência começa no NSR 1 na primeira batida)."
                  ) : repp ? (
                    <>
                      <b>{repp.punches}</b> marcações · {repp.records} registros (NSR 1 a{" "}
                      {repp.nsr ?? 0})
                      {repp.first
                        ? ` · ${formatDateBr(repp.first)} a ${formatDateBr(repp.last)}`
                        : ""}
                    </>
                  ) : (
                    <span style={{ color: "var(--danger,#dc2626)" }}>
                      Empresa sem CNPJ/CPF no cadastro: não tem AFD.
                    </span>
                  )}
                </div>
              </div>
              <div className="acoes">
                <button
                  className="btn primary"
                  disabled={generating || !repp}
                  onClick={generateMain}
                >
                  <i className="ti ti-file-download" /> Gerar e baixar
                </button>
              </div>
            </>
          )}
        </div>
        {aej ? (
          <div className="linha" style={{ marginTop: 10 }}>
            <Field label="De" className="curto">
              <input type="date" value={start} onChange={(e) => setStart(e.target.value)} />
            </Field>
            <Field label="Até" className="curto">
              <input type="date" value={end} onChange={(e) => setEnd(e.target.value)} />
            </Field>
            <button
              className="btn ghost"
              onClick={() => {
                const p = companyPeriod(F, company);
                setStart(p.start);
                setEnd(p.end);
              }}
            >
              <i className="ti ti-calendar-event" /> Período da empresa
            </button>
            <div className="acoes">
              <button className="btn primary" disabled={generating} onClick={generateMain}>
                <i className="ti ti-file-download" /> Gerar e baixar
              </button>
            </div>
          </div>
        ) : null}
      </div>

      {!aej ? <RepConfig cfg={cfg} setCfg={setCfg} saveCfg={saveCfg} /> : null}

      {!aej && physical.length ? (
        <PhysicalReps
          physical={physical}
          generating={generating}
          generate={generate}
          company={company}
        />
      ) : null}

      <FiscalOutput output={output} j={j} rows={rows} aej={aej} cert={cert} />
    </>
  );
}
