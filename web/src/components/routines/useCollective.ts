/* Estado, busca e ações em lote do Tratamento coletivo */
import { useEffect, useMemo, useState } from "react";
import { reportsService } from "../../service/reports";
import { timesheetService } from "../../service/timesheet";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import {
  companyPeriod,
  countByType,
  key,
  pendingBody,
  type CollectiveFilter,
  type Filters,
  type PendingItem,
} from "../../utils/routines/collective";

export function useCollective() {
  const toast = useToast();
  const [F, setF] = useState<Filters | null>(null);
  const [error, setError] = useState("");
  const [f, setFl] = useState<CollectiveFilter>({
    companyId: "",
    departmentId: "",
    roleId: "",
    start: "",
    end: "",
    minimumLateMinutes: "5",
  });
  const [types, setTypes] = useState<Record<string, boolean>>({
    missing_punch: true,
    absence: true,
    late: true,
    early_leave: true,
  });
  const [items, setItems] = useState<PendingItem[] | null>(null);
  const [searched, setSearched] = useState<typeof f | null>(null);
  const [sel, setSel] = useState<Set<string>>(new Set());
  const [typeFilter, setTypeFilter] = useState("");
  const [searching, setSearching] = useState(false);
  const [action, setAction] = useState<"sugestao" | "abono" | "atividade" | "lancamento" | null>(
    null,
  );
  const [progressInfo, setProgressInfo] = useState<{
    title: string;
    done: number;
    total: number;
    name: string;
  } | null>(null);
  const [errors, setErrors] = useState<{ title: string; l: string[] } | null>(null);
  const period = companyPeriod;
  useEffect(() => {
    reportsService
      .filters<Filters>()
      .then((r) => {
        setF(r);
        setFl((x) => ({ ...x, ...companyPeriod(r, "") }));
      })
      .catch((e: unknown) => setError(errorText(e)));
  }, []);
  async function doSearch(filter = f) {
    if (!Object.values(types).some(Boolean))
      return toast("Marque pelo menos um tipo de inconsistência.", "erro");
    setSearching(true);
    try {
      const r = await timesheetService.collectivePending<PendingItem[]>(pendingBody(filter, types));
      setItems(r ?? []);
      setSearched(filter);
      setSel(new Set());
      setTypeFilter("");
    } catch (e) {
      setError(errorText(e));
    } finally {
      setSearching(false);
    }
  }
  const l = useMemo(() => items ?? [], [items]);
  const counter = useMemo(() => countByType(l), [l]);
  const vis = l.filter((i) => !typeFilter || i.type === typeFilter);
  const chosenItems = l.filter((i) => sel.has(key(i)));
  const company = F?.companies.find((x) => String(x.id) === searched?.companyId);
  const closed = !!company?.start && !!searched && searched.start < company.start;
  /** executa colaborador por colaborador, com progresso; no fim busca de novo */
  async function inBatch<T extends { employeeId: number; name: string }>(
    title: string,
    groups: Map<number, T[]>,
    fn: (pk: number, list: T[]) => Promise<unknown>,
  ) {
    const failures: string[] = [];
    let k = 0;
    for (const [pk, list] of groups) {
      setProgressInfo({ title, done: k, total: groups.size, name: list[0]?.name ?? "" });
      try {
        await fn(pk, list);
      } catch (e) {
        failures.push(`${list[0]?.name ?? pk}: ${errorText(e)}`);
      }
      k++;
    }
    setProgressInfo(null);
    if (failures.length)
      setErrors({
        title: `${title}: ${groups.size - failures.length} ok, ${failures.length} com erro`,
        l: failures,
      });
    else toast(`${title}: ${groups.size} colaborador(es) tratados.`);
    if (searched) await doSearch(searched);
  }
  function openAction(a: NonNullable<typeof action>) {
    if (!chosenItems.length) return toast("Marque as linhas que deseja tratar.", "erro");
    if (a === "sugestao" && !chosenItems.some((i) => i.type === "missing_punch"))
      return toast("A sugestão de inclusão vale só para linhas de F.M. / batidas ímpares.", "erro");
    if (a === "abono" && !chosenItems.some((i) => i.eventId))
      return toast("O abono vale para faltas, atrasos e saídas (linhas com evento).", "erro");
    setAction(a);
  }
  const toggle = (k: string, on: boolean) =>
    setSel((s) => {
      const n = new Set(s);
      if (on) n.add(k);
      else n.delete(k);
      return n;
    });
  return {
    F,
    error,
    f,
    setFl,
    types,
    setTypes,
    items,
    searched,
    sel,
    setSel,
    typeFilter,
    setTypeFilter,
    searching,
    action,
    setAction,
    progressInfo,
    errors,
    setErrors,
    period,
    doSearch,
    l,
    counter,
    vis,
    chosenItems,
    company,
    closed,
    inBatch,
    openAction,
    toggle,
  };
}
