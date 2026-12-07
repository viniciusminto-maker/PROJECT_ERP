/* Estado dos painéis (gerencial e absenteísmo); filtros e dados ficam em cache por sessão da página */
import { useEffect, useMemo, useState } from "react";
import { dashboardsService } from "../../service/dashboards";
import { errorText } from "../../utils/format";
import {
  consolidate,
  relativeMonth,
  type DashboardData,
  type State,
  type DashboardFilters,
} from "../../utils/dashboards/data";
import { drillDownState, groupLabelOf, type ShortcutKey } from "../../utils/dashboards/dashboard";

let filtersCache: Promise<DashboardFilters> | null = null;
const filters = () =>
  (filtersCache ??= dashboardsService.filters().catch((e: unknown) => {
    filtersCache = null;
    throw e;
  }));
const dataCache = new Map<string, Promise<DashboardData>>();
function periodData(start: string, end: string) {
  const k = start + "|" + end;
  let p = dataCache.get(k);
  if (!p) {
    p = dashboardsService.data(start, end).catch((e: unknown) => {
      dataCache.delete(k);
      throw e;
    });
    dataCache.set(k, p);
  }
  return p;
}
// o filtro escolhido vale para os dois painéis enquanto a página estiver aberta
let savedState: State | null = null;

/** estado do painel: filtros, período (campos e aplicado), dados do servidor e a consolidação */
export function useDashboard() {
  const [F, setF] = useState<DashboardFilters | null>(null);
  const [filterError, setFilterError] = useState("");
  const [state, setRawState] = useState<State>(
    () =>
      savedState ?? {
        start: "",
        end: "",
        company: "",
        department: "",
        jobTitle: "",
        employee: "",
        group: "company",
        includeLeave: true,
      },
  );
  const [period, setPeriod] = useState({ start: state.start, end: state.end }); // o que está nos campos (vale só com "Atualizar")
  const [D, setD] = useState<{ k: string; d?: DashboardData; error?: string } | null>(null);
  const setState = (f: (e: State) => State) => setRawState((e) => (savedState = f(e)));

  useEffect(() => {
    filters()
      .then((f) => {
        setF(f);
        const e0 = f.companies[0];
        if (e0?.start && e0.end) {
          setRawState((e) =>
            e.start ? e : (savedState = { ...e, start: e0.start ?? "", end: e0.end ?? "" }),
          );
          setPeriod((p) => (p.start ? p : { start: e0.start ?? "", end: e0.end ?? "" }));
        }
      })
      .catch((e: unknown) => setFilterError(errorText(e)));
  }, []);

  const valid = !!state.start && !!state.end && state.start <= state.end;
  const key = state.start + "|" + state.end;
  useEffect(() => {
    if (!valid) return;
    let alive = true;
    periodData(state.start, state.end)
      .then((d) => alive && setD({ k: key, d }))
      .catch((e: unknown) => alive && setD({ k: key, error: errorText(e) }));
    return () => {
      alive = false;
    };
  }, [key, valid, state.start, state.end]);

  const data = D?.k === key ? D : null;
  const C = useMemo(() => (F && data?.d ? consolidate(data.d, F, state) : null), [F, data, state]);

  function apply(start: string, end: string) {
    setPeriod({ start, end });
    setState((e) => ({ ...e, start, end }));
  }
  function shortcut(a: ShortcutKey) {
    if (!F) return;
    if (a === "company") {
      const e = F.companies.find((x) => x.id === Number(state.company)) ?? F.companies[0];
      if (e?.start && e.end) apply(e.start, e.end);
    }
    if (a === "month") apply(...relativeMonth(0));
    if (a === "previous") apply(...relativeMonth(-1));
    if (a === "90") {
      const d = new Date();
      const end = d.toISOString().slice(0, 10);
      d.setDate(d.getDate() - 89);
      apply(d.toISOString().slice(0, 10), end);
    }
  }
  function drillDown(k: number) {
    const v = String(k);
    setState((e) => drillDownState(e, v));
  }
  function groupLabel(k: number) {
    return groupLabelOf(F, state, k);
  }

  return {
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
  };
}
