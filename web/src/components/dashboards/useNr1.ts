/* Estado do monitor NR-1 (filtros e período ficam guardados entre as visitas à tela, como antes) */
import { useEffect, useState } from "react";
import { dashboardsService } from "../../service/dashboards";
import { nr1Service } from "../../service/nr1";
import { errorText } from "../../utils/format";
import type { DashboardFilters } from "../../utils/dashboards/data";
import type { Nr1Data, Nr1State } from "../../model/nr1";
import { crop, nr1DataQuery } from "../../utils/dashboards/nr1";

let filtersCache: Promise<DashboardFilters> | null = null;
const filters = () =>
  (filtersCache ??= dashboardsService.filters().catch((e: unknown) => {
    filtersCache = null;
    throw e;
  }));
let savedState: Nr1State | null = null;

/** estado do monitor NR-1: filtros, período, leituras e o colaborador aberto */
export function useNr1() {
  const [F, setF] = useState<DashboardFilters | null>(null);
  const [error, setError] = useState("");
  const [state, setRawState] = useState<Nr1State>(
    () =>
      savedState ?? {
        from: "",
        to: "",
        companyId: "",
        departmentId: "",
        jobTitleId: "",
        personId: "",
        window: "24h",
      },
  );
  const [dates, setDates] = useState({ from: state.from, to: state.to });
  const [D, setD] = useState<{ k: string; d?: Nr1Data; erro?: string } | null>(null);
  const [n, setN] = useState(0); // recarregar
  const [isOpen, setIsOpen] = useState<number | null>(null);
  const setState = (f: (e: Nr1State) => Nr1State) => setRawState((e) => (savedState = f(e)));

  useEffect(() => {
    filters()
      .then((f) => {
        setF(f);
        const e0 = f.companies?.[0];
        const [start, end] = e0?.start && e0.end ? [e0.start, e0.end] : crop("30");
        setRawState((e) => (e.from ? e : (savedState = { ...e, from: start, to: end })));
        setDates((d) => (d.from ? d : { from: start, to: end }));
      })
      .catch((e: unknown) => setError(errorText(e)));
  }, []);

  const key = [
    state.window,
    state.from,
    state.to,
    state.companyId,
    state.departmentId,
    state.jobTitleId,
    state.personId,
    n,
  ].join("|");
  const ready = !!state.from && !!state.to && state.from <= state.to;
  useEffect(() => {
    if (!ready) return;
    let alive = true;
    nr1Service
      .data(nr1DataQuery(state))
      .then(
        (d) =>
          alive &&
          setD({
            k: key,
            d: {
              ...d,
              series: d.series ?? [],
              items: (d.items ?? []).map((i) => ({
                ...i,
                days: (i.days ?? []).map((x) => ({ ...x, readings: x.readings ?? [] })),
              })),
              bands: d.bands ?? [],
            },
          }),
      )
      .catch((e: unknown) => alive && setD({ k: key, erro: errorText(e) }));
    return () => {
      alive = false;
    };
  }, [key, ready, state]);

  function period(a: string) {
    if (a === "24h") {
      setState((e) => ({ ...e, window: "24h" }));
      return;
    }
    const [start, end] = a === "ok" ? [dates.from || state.from, dates.to || state.to] : crop(a);
    setDates({ from: start, to: end });
    setState((e) => ({ ...e, window: "day", from: start, to: end }));
  }

  const data = D?.k === key ? D : null;
  return { F, error, state, setState, dates, setDates, data, setN, isOpen, setIsOpen, period };
}
