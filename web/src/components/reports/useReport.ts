import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { reportsService } from "../../service/reports";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { csvText, type Row } from "../../utils/reports/formats";
import { build } from "./buildReport";
import {
  type ReportType,
  type ReportValues,
  REPORTS,
  reportBody,
  type Item,
  type Filters,
  OCCURRENCE_TYPES,
  periodOf,
  filterPeople,
} from "../../utils/reports/reportConfig";

// filtros e eventos carregam uma vez por sessão da tela (são os mesmos para os 5 relatórios)
let filterCache: Promise<{ filters: Filters; events: Item[] }> | null = null;
const loadFilters = () => {
  filterCache ??= Promise.all([
    reportsService.filters<Filters>(),
    reportsService
      .events()
      .then((l): Item[] => l ?? [])
      .catch(() => [] as Item[]),
  ])
    .then(([filters, events]) => ({ filters, events }))
    .catch((e: unknown) => {
      filterCache = null;
      throw e;
    });
  return filterCache;
};

/** estado de um relatório: filtros, colaboradores escolhidos, geração, impressão e CSV */
export function useReport(type: ReportType) {
  const cfg = REPORTS[type];
  const toast = useToast();
  const [data, setData] = useState<{ filters: Filters; events: Item[] } | null>(null);
  const [error, setError] = useState("");
  const [v, setV] = useState<ReportValues>({
    companyId: "",
    departmentId: "",
    jobTitleId: "",
    start: "",
    end: "",
    referenceDate: "",
    includeDismissed: false,
    minimumLateness: "0",
    minimumOvertime: "0",
    showZeros: false,
    subtotals: true,
    summaryOnly: true,
    payrollOnly: false,
  });
  const [types, setTypes] = useState<Record<string, boolean>>(() =>
    Object.fromEntries(OCCURRENCE_TYPES.map(([k, , on]) => [k, on])),
  );
  const [events, setEvents] = useState<Set<number>>(new Set());
  const [sel, setSel] = useState<Set<number>>(new Set());
  const [search, setSearch] = useState("");
  const [isOpen, setIsOpen] = useState(false);
  const [generating, setGenerating] = useState(false);
  const [output, setOutput] = useState<{ content: ReactNode; csv: Row[] | null } | null>(null);
  const [exitError, setExitError] = useState("");
  const box = useRef<HTMLDivElement>(null);

  useEffect(() => {
    loadFilters()
      .then((d) => {
        setData(d);
        const p = periodOf(d.filters, "");
        setV((x) => ({ ...x, start: p.start, end: p.end, referenceDate: p.start }));
      })
      .catch((e: unknown) => setError("Erro ao carregar filtros: " + errorText(e)));
  }, []);

  // fecha a lista de colaboradores ao clicar fora
  useEffect(() => {
    if (!isOpen) return;
    const f = (e: MouseEvent) =>
      box.current && !box.current.contains(e.target as Node) && setIsOpen(false);
    document.addEventListener("mousedown", f);
    return () => document.removeEventListener("mousedown", f);
  }, [isOpen]);

  const filtered = useMemo(
    () =>
      data
        ? filterPeople(
            data.filters.employees,
            {
              companyId: v.companyId,
              departmentId: v.departmentId,
              jobTitleId: v.jobTitleId,
              includeDismissed: v.includeDismissed,
            },
            search,
          )
        : [],
    [data, v.companyId, v.departmentId, v.jobTitleId, v.includeDismissed, search],
  );
  const filteredWithoutSearch = useMemo(
    () =>
      data
        ? filterPeople(data.filters.employees, {
            companyId: v.companyId,
            departmentId: v.departmentId,
            jobTitleId: v.jobTitleId,
            includeDismissed: v.includeDismissed,
          })
        : [],
    [data, v.companyId, v.departmentId, v.jobTitleId, v.includeDismissed],
  );

  const changeFilter = (
    k: "companyId" | "departmentId" | "jobTitleId" | "includeDismissed",
    value: string | boolean,
  ) => {
    setSel(new Set());
    setV((x) => {
      const n = { ...x, [k]: value };
      if (k === "companyId" && data) {
        const p = periodOf(data.filters, String(value));
        return { ...n, start: p.start, end: p.end, referenceDate: p.start };
      }
      return n;
    });
  };

  async function generate() {
    if (!data) return;
    const persons = sel.size ? [...sel] : filteredWithoutSearch.map((p) => p.id);
    if (!persons.length) return toast("Nenhum colaborador nos filtros escolhidos.", "erro");
    if (type !== "closure" && v.start > v.end)
      return toast("A data inicial não pode ser maior que a final.", "erro");
    if (type === "totals" && !events.size)
      return toast("Marque pelo menos um evento para totalizar.", "erro");
    if (
      type === "timeCard" &&
      persons.length > 60 &&
      !window.confirm(`Gerar o espelho de ${persons.length} colaboradores pode demorar. Continuar?`)
    )
      return;
    const body = reportBody(type, v, persons, [...events], types);
    setGenerating(true);
    setExitError("");
    setOutput(null);
    try {
      const j = await reportsService.generate(type, body);

      setOutput(build(type, j, { subtotals: v.subtotals }));
    } catch (e) {
      setExitError(errorText(e));
    } finally {
      setGenerating(false);
    }
  }

  function printPage() {
    // só o relatório aparece na impressão (relatorio.css @media print); a orientação vai num @page posto na hora
    const st = document.createElement("style");
    st.textContent = `@page{size:A4 ${cfg.landscape ? "landscape" : "portrait"};margin:10mm}`;
    document.head.appendChild(st);
    const clear = () => {
      st.remove();
      window.removeEventListener("afterprint", clear);
    };
    window.addEventListener("afterprint", clear);
    window.print();
    setTimeout(clear, 60_000);
  }
  function download() {
    if (!output?.csv) return;
    const a = document.createElement("a");
    a.href = URL.createObjectURL(
      new Blob([csvText(output.csv)], { type: "text/csv;charset=utf-8" }),
    );
    a.download = `${cfg.title.replace(/\s+/g, "_")}_${new Date().toISOString().slice(0, 10)}.csv`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 2000);
  }
  return {
    cfg,
    data,
    error,
    v,
    setV,
    types,
    setTypes,
    events,
    setEvents,
    sel,
    setSel,
    search,
    setSearch,
    isOpen,
    setIsOpen,
    generating,
    output,
    exitError,
    box,
    filtered,
    filteredWithoutSearch,
    changeFilter,
    generate,
    printPage,
    download,
  };
}
