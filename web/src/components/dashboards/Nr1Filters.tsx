import { Field } from "../common/Field";
import type { DashboardFilters } from "../../utils/dashboards/data";
import type { Dispatch, SetStateAction } from "react";
import type { Nr1State } from "../../model/nr1";

/** filtros do monitor NR-1: atalhos de período, datas, empresa, departamento, cargo e colaborador */
export function Nr1Filters({
  F,
  state,
  setState,
  dates,
  setDates,
  setN,
  period,
}: {
  F: DashboardFilters;
  state: Nr1State;
  setState: (f: (e: Nr1State) => Nr1State) => void;
  dates: { from: string; to: string };
  setDates: Dispatch<SetStateAction<{ from: string; to: string }>>;
  setN: Dispatch<SetStateAction<number>>;
  period: (a: string) => void;
}) {
  const opt = (l: Array<{ id: number; description: string }>) =>
    l.map((x) => (
      <option key={x.id} value={x.id}>
        {x.description}
      </option>
    ));
  const inDays = state.window === "day";
  return (
    <div className="rel-filtros db-filtros" id="nr1-analise">
      <div className="linha" style={{ alignItems: "flex-end" }}>
        <div className="f" style={{ flex: "0 1 auto" }}>
          <label>Analisar por data ou período</label>
          <div className="db-atalhos">
            <button
              className={"btn " + (inDays ? "ghost" : "primary")}
              title="Janela rolante: junta as leituras das últimas 24 horas (ontem à noite + hoje de manhã)"
              onClick={() => period("24h")}
            >
              <i className="ti ti-clock-24" /> Últimas 24 horas
            </button>
            {(
              [
                ["hoje", "Hoje", "ti-calendar-day"],
                ["semana", "Esta semana", "ti-calendar-week"],
                ["mes", "Este mês", "ti-calendar-month"],
                ["ano", "Este ano", "ti-calendar"],
              ] as const
            ).map(([k, r, ico]) => (
              <button
                key={k}
                className={"btn" + (inDays ? "" : " ghost")}
                onClick={() => period(k)}
              >
                <i className={"ti " + ico} /> {r}
              </button>
            ))}
            <button className="btn ghost" onClick={() => period("7")}>
              Últimos 7 dias
            </button>
            <button className="btn ghost" onClick={() => period("30")}>
              Últimos 30 dias
            </button>
          </div>
        </div>
        <div className="acoes">
          <button className="btn primary" onClick={() => period("ok")}>
            <i className="ti ti-refresh" /> Aplicar período
          </button>
        </div>
      </div>
      <div className="linha" style={{ marginTop: 10 }}>
        <Field label="De" className="curto">
          <input
            type="date"
            value={dates.from}
            onChange={(e) => setDates((d) => ({ ...d, from: e.target.value }))}
          />
        </Field>
        <Field label="Até" className="curto">
          <input
            type="date"
            value={dates.to}
            onChange={(e) => setDates((d) => ({ ...d, to: e.target.value }))}
          />
        </Field>
        <Field label="Empresa">
          <select
            value={state.companyId}
            onChange={(e) => {
              const v = e.target.value;
              setState((x) => ({ ...x, companyId: v, personId: "" }));
            }}
          >
            <option value="">Todas</option>
            {opt(F.companies)}
          </select>
        </Field>
        <Field label="Departamento">
          <select
            value={state.departmentId}
            onChange={(e) => {
              const v = e.target.value;
              setState((x) => ({ ...x, departmentId: v }));
            }}
          >
            <option value="">Todos</option>
            {opt(F.departments)}
          </select>
        </Field>
        <Field label="Cargo">
          <select
            value={state.jobTitleId}
            onChange={(e) => {
              const v = e.target.value;
              setState((x) => ({ ...x, jobTitleId: v }));
            }}
          >
            <option value="">Todos</option>
            {opt(F.jobTitles)}
          </select>
        </Field>
        <Field label="Colaborador">
          <select
            value={state.personId}
            onChange={(e) => {
              const v = e.target.value;
              setState((x) => ({ ...x, personId: v }));
            }}
          >
            <option value="">Todos</option>
            {F.employees
              .filter((p) => !state.companyId || p.companyId === Number(state.companyId))
              .map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                  {p.dismissed ? " (desligado)" : ""}
                </option>
              ))}
          </select>
        </Field>
        <button
          className="btn ghost"
          title="Limpar filtros"
          aria-label="Limpar filtros"
          onClick={() => {
            setState((x) => ({
              ...x,
              companyId: "",
              departmentId: "",
              jobTitleId: "",
              personId: "",
              window: "24h",
            }));
            setN((v) => v + 1);
          }}
        >
          <i className="ti ti-filter-off" />
        </button>
      </div>
      {/* prettier-ignore */}
      <small className="db-nota">
        Escolher um dia, uma semana, um mês ou um ano passa a analisar os{" "}
        <b>dias do calendário</b>; o botão <b>Últimas 24 horas</b> volta para a janela rolante
        (padrão), que junta a noite de ontem com a manhã de hoje.
      </small>
    </div>
  );
}
