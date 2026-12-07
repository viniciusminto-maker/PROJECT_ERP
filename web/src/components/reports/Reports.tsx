/*
 * Relatórios: espelho de ponto, fechamento, ocorrências, banco de horas e totalizador acumulado.
 * Mesmas rotas (POST /api/reports/*), filtros e visual do painel atual (src/js/relatorios.js): o relatório sai na tela,
 * imprime / vira PDF pelo navegador (só o relatório; espelho, ocorrências e totalizador em paisagem) e baixa em CSV.
 */
import { Navigate, useParams } from "react-router";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { type ReportType, REPORT_PATH } from "../../utils/reports/reportConfig";
import { useReport } from "./useReport";
import { ReportFilterPanel } from "./ReportFilterPanel";
import "../../assets/styles/report.css";

export function ReportRoute() {
  const { tipo: slug } = useParams();
  const type = (Object.keys(REPORT_PATH) as ReportType[]).find((k) => REPORT_PATH[k] === slug);
  if (!type) return <Navigate to="/reports/time-card" replace />;
  return <Report key={type} type={type} />;
}

function Report({ type }: { type: ReportType }) {
  const report = useReport(type);
  const { cfg, data, error, generating, output, exitError } = report;
  if (error)
    return (
      <>
        <PageHeader title={cfg.title} text={cfg.sub} />
        <Notice type="warn" text={error} />
      </>
    );
  if (!data)
    return (
      <>
        <PageHeader title={cfg.title} text={cfg.sub} />
        <div className="empty-state">Carregando filtros…</div>
      </>
    );
  return (
    <>
      <PageHeader title={cfg.title} text={cfg.sub} />
      <ReportFilterPanel type={type} data={data} report={report} />
      <div className="rel-saida">
        {exitError ? (
          <div className="aviso" style={{ margin: 10 }}>
            <i className="ti ti-alert-circle" /> {exitError}
          </div>
        ) : generating ? (
          <div className="vazio">
            <i className="ti ti-loader-2" /> Gerando relatório…
          </div>
        ) : output ? (
          <div className="rp">{output.content}</div>
        ) : (
          <div className="vazio">
            Escolha os filtros e clique em <b>Gerar</b>.
          </div>
        )}
      </div>
    </>
  );
}
