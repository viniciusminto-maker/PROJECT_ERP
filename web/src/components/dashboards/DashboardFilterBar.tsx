import { Field } from "../common/Field";
import type { State, DashboardFilters } from "../../utils/dashboards/data";
import type { Dispatch, SetStateAction } from "react";
import { GROUP_LABEL, upper, type ShortcutKey } from "../../utils/dashboards/dashboard";

/** filtros do painel: período (com atalhos), empresa, departamento, cargo, colaborador e agrupamento */
export function DashboardFilterBar({
  F,
  state,
  setState,
  period,
  setPeriod,
  apply,
  shortcut,
}: {
  F: DashboardFilters;
  state: State;
  setState: (f: (e: State) => State) => void;
  period: { start: string; end: string };
  setPeriod: Dispatch<SetStateAction<{ start: string; end: string }>>;
  apply: (start: string, end: string) => void;
  shortcut: (a: ShortcutKey) => void;
}) {
  const opt = (l: Array<{ id: number; description: string }>) =>
    l.map((x) => (
      <option key={x.id} value={x.id}>
        {x.description}
      </option>
    ));
  const personCompany = F.employees.filter(
    (p) => !state.company || p.companyId === Number(state.company),
  );
  return (
    <div className="rel-filtros db-filtros">
      <div className="linha">
        <Field label="De" className="curto">
          <input
            type="date"
            value={period.start}
            onChange={(e) => setPeriod((p) => ({ ...p, start: e.target.value }))}
          />
        </Field>
        <Field label="Até" className="curto">
          <input
            type="date"
            value={period.end}
            onChange={(e) => setPeriod((p) => ({ ...p, end: e.target.value }))}
          />
        </Field>
        <div className="f" style={{ flex: "0 1 auto" }}>
          <label>Atalhos</label>
          <div className="db-atalhos">
            <button className="btn ghost" onClick={() => shortcut("company")}>
              Período da empresa
            </button>
            <button className="btn ghost" onClick={() => shortcut("month")}>
              Mês atual
            </button>
            <button className="btn ghost" onClick={() => shortcut("previous")}>
              Mês anterior
            </button>
            <button className="btn ghost" onClick={() => shortcut("90")}>
              90 dias
            </button>
          </div>
        </div>
        <div className="acoes">
          <button className="btn primary" onClick={() => apply(period.start, period.end)}>
            <i className="ti ti-refresh" /> Atualizar
          </button>
        </div>
      </div>
      <div className="linha" style={{ marginTop: 10 }}>
        <Field label="Empresa">
          <select
            value={state.company}
            onChange={(e) => {
              const v = e.target.value;
              setState((x) => ({ ...x, company: v, employee: "" }));
            }}
          >
            <option value="">Todas</option>
            {opt(F.companies)}
          </select>
        </Field>
        <Field label="Departamento">
          <select
            value={state.department}
            onChange={(e) => {
              const v = e.target.value;
              setState((x) => ({ ...x, department: v }));
            }}
          >
            <option value="">Todos</option>
            {opt(F.departments)}
          </select>
        </Field>
        <Field label="Cargo">
          <select
            value={state.jobTitle}
            onChange={(e) => {
              const v = e.target.value;
              setState((x) => ({ ...x, jobTitle: v }));
            }}
          >
            <option value="">Todos</option>
            {opt(F.jobTitles)}
          </select>
        </Field>
        <Field label="Colaborador">
          <select
            value={state.employee}
            onChange={(e) => {
              const v = e.target.value;
              setState((x) => ({ ...x, employee: v }));
            }}
          >
            <option value="">Todos</option>
            {personCompany.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
                {p.dismissed ? " (desligado)" : ""}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Agrupar por" className="curto">
          <select
            value={state.group}
            onChange={(e) => {
              const v = e.target.value as State["group"];
              setState((x) => ({ ...x, group: v }));
            }}
          >
            {(["company", "department", "jobTitle", "employee"] as const).map((g) => (
              <option key={g} value={g}>
                {upper(GROUP_LABEL[g])}
              </option>
            ))}
          </select>
        </Field>
        <button
          className="btn ghost"
          title="Limpar filtros"
          aria-label="Limpar filtros"
          onClick={() =>
            setState((x) => ({
              ...x,
              company: "",
              department: "",
              jobTitle: "",
              employee: "",
              group: "company",
            }))
          }
        >
          <i className="ti ti-filter-off" />
        </button>
      </div>
    </div>
  );
}
