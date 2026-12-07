/*
 * Painéis: gerencial (HE, adicional noturno, positivos × negativos) e absenteísmo.
 * Mesmas rotas do painel atual (src/js/dashboard.js): GET /api/reports/filters e /api/dashboard/data?startDate&endDate.
 * O período busca no servidor; os demais filtros recalculam no navegador (dados.ts).
 */
import { PageHeader } from "../common/PageHeader";
import type { DashboardType } from "../../utils/dashboards/dashboard";
import { useDashboard } from "./useDashboard";
import { DashboardFilterBar } from "./DashboardFilterBar";
import { DashboardBody } from "./DashboardBody";
import "../../assets/styles/report.css";

export function Dashboard({ type }: { type: DashboardType }) {
  const {
    F,
    filterError,
    state,
    setState,
    period,
    setPeriod,
    data,
    C,
    apply,
    shortcut,
    drillDown,
    groupLabel,
  } = useDashboard();
  const title = type === "gerencial" ? "Painel gerencial" : "Absenteísmo";
  const sub =
    type === "gerencial"
      ? "Hora extra, adicional noturno, positivos e negativos por empresa, departamento, cargo ou colaborador"
      : "Faltas, atrasos, saídas e afastamentos sobre as horas previstas";
  if (filterError)
    return (
      <>
        <PageHeader title={title} text={sub} />
        <div className="aviso">{filterError}</div>
      </>
    );
  if (!F)
    return (
      <>
        <PageHeader title={title} text={sub} />
        <div className="rel-saida">
          <div className="vazio">
            <i className="ti ti-loader-2" /> Carregando…
          </div>
        </div>
      </>
    );

  return (
    <>
      <PageHeader title={title} text={sub} />
      <DashboardFilterBar
        F={F}
        state={state}
        setState={setState}
        period={period}
        setPeriod={setPeriod}
        apply={apply}
        shortcut={shortcut}
      />
      <DashboardBody
        type={type}
        F={F}
        state={state}
        setState={setState}
        data={data}
        C={C}
        drillDown={drillDown}
        groupLabel={groupLabel}
      />
    </>
  );
}
