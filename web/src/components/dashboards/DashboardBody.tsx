import type { ReactNode } from "react";
import type {
  Consolidated,
  DashboardData,
  State,
  DashboardFilters,
} from "../../utils/dashboards/data";
import { type DashboardType, filterTrail } from "../../utils/dashboards/dashboard";
import { General } from "./DashboardGeneral";
import { Absenteeism } from "./DashboardAbsenteeism";

/** conteúdo do painel conforme a situação (sem período, erro, carregando ou os gráficos) */
export function DashboardBody({
  type,
  F,
  state,
  setState,
  data,
  C,
  drillDown,
  groupLabel,
}: {
  type: DashboardType;
  F: DashboardFilters;
  state: State;
  setState: (f: (e: State) => State) => void;
  data: { k: string; d?: DashboardData; error?: string } | null;
  C: Consolidated | null;
  drillDown: (k: number) => void;
  groupLabel: (k: number) => string;
}) {
  const trail = filterTrail(F, state);
  const click = state.group !== "employee" || !state.employee ? drillDown : undefined;

  let body: ReactNode;
  if (!state.start || !state.end)
    body = (
      <div className="rel-saida">
        <div className="vazio">Escolha o período.</div>
      </div>
    );
  else if (state.start > state.end)
    body = <div className="aviso">A data inicial não pode ser maior que a final.</div>;
  else if (data?.error)
    body = (
      <div className="aviso">
        <i className="ti ti-alert-circle" />
        <span>{data.error}</span>
      </div>
    );
  else if (!C || !data?.d)
    body = (
      <div className="rel-saida">
        <div className="vazio">
          <i className="ti ti-loader-2" /> Carregando…
        </div>
      </div>
    );
  else
    body = (
      <>
        {!data.d.totals.length ? (
          <div className="aviso info">
            <i className="ti ti-info-circle" />
            <span>
              Nenhum evento calculado nesse período. Os painéis usam os totais gravados pelo
              cálculo/fechamento — rode o fechamento do período ou escolha outras datas.
            </span>
          </div>
        ) : null}
        {trail.length ? (
          <div className="db-trilha">
            <i className="ti ti-filter" />{" "}
            {trail.map(([k, n]) => (
              <span key={k}>
                {n ?? "?"}{" "}
                <button
                  title="Remover filtro"
                  aria-label={`Remover filtro ${n ?? ""}`}
                  onClick={() => setState((e) => ({ ...e, [k]: "" }))}
                >
                  ×
                </button>
              </span>
            ))}
          </div>
        ) : null}
        {type === "gerencial" ? (
          <General C={C} state={state} label={groupLabel} click={click} />
        ) : (
          <Absenteeism
            C={C}
            state={state}
            F={F}
            label={groupLabel}
            click={click}
            setAfast={(leave) => setState((e) => ({ ...e, includeLeave: leave }))}
          />
        )}
      </>
    );
  return body;
}
