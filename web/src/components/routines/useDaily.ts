/* Estado, carga e ações do Ponto diário (um dia, todos os colaboradores) */
import { useCallback, useEffect, useMemo, useState } from "react";
import { routinesService } from "../../service/routines";
import { timesheetService } from "../../service/timesheet";
import { formatDateBr, errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Question } from "../timesheet/Dialogs";
import { todayIso } from "../../utils/routines/format";
import {
  filterDaily,
  isPending,
  parseHours,
  planPunches,
  validOnes,
} from "../../utils/routines/daily";
import type { DailyPunch, DailyResponse } from "../../model/routines";
import { useCompanies } from "./data";

export type DailyDialog = { t: "include" | "excuse"; pks: number[] };
export type ExcuseResult = {
  source: number;
  target: number;
  justification: number | null;
  hours: string;
};

const memory = { company: 0, day: "" };

export function useDaily() {
  const toast = useToast();
  const { companies, error } = useCompanies();
  const [company, setCompany] = useState(memory.company);
  const [day, setDay] = useState(memory.day || todayIso());
  const [filter, setFilter] = useState("todos");
  const [search, setSearch] = useState("");
  const [data, setData] = useState<Pick<DailyResponse, "items" | "future"> | null>(null);
  const [listError, setListError] = useState("");
  const [sel, setSel] = useState<Set<number>>(new Set());
  const [inclusion, setInclusion] = useState<Record<number, string>>({});
  const [question, setQuestion] = useState<Question | null>(null);
  const [dialog, setDialog] = useState<DailyDialog | null>(null);
  const [rollover, setRollover] = useState<{ pks: number[]; hours: string[] } | null>(null);
  const [errors, setErrors] = useState<string[]>([]);
  const [n, setN] = useState(0);
  const effectiveCompany =
    company && companies?.some((e) => e.id === company) ? company : (companies?.[0]?.id ?? 0);
  useEffect(() => {
    memory.company = effectiveCompany;
    memory.day = day;
    if (!effectiveCompany) return;
    let alive = true;
    routinesService
      .daily(effectiveCompany, day)
      .then((r) => {
        if (alive) {
          setData({ items: r.items ?? [], future: !!r.future });
          setListError("");
          setSel((s) => new Set([...s].filter((pk) => r.items?.some((x) => x.id === pk))));
        }
      })
      .catch((e: unknown) => alive && setListError(errorText(e)));
    return () => {
      alive = false;
    };
  }, [effectiveCompany, day, n]);
  const reload = useCallback(() => setN((x) => x + 1), []);
  const items = useMemo(() => data?.items ?? [], [data]);
  const vis = filterDaily(items, search, filter);
  const without = items.filter((x) => !validOnes(x.day).length).length;
  const pendingItem = items.filter((x) => isPending(x.day)).length;
  const d0 = items.find((x) => x.day)?.day;

  /** período já fechado: alterar exige novo fechamento (confirma uma vez) */
  const withClosed = (pks: number[], action: () => void) => {
    const f = items.filter((x) => pks.includes(x.id) && x.alreadyClosed);
    if (!f.length) return action();
    setQuestion({
      title: "Período já fechado",
      text: `${f.length} colaborador(es) estão com o período já fechado (só consulta). Se alterar, será preciso fechar de novo (um novo fechamento, que substitui o anterior).`,
      ok: "Alterar mesmo assim",
      danger: true,
      action,
    });
  };
  async function inBatch(pks: number[], fn: (pk: number) => Promise<unknown>, msgOk: string) {
    const failures: string[] = [];
    for (const pk of pks) {
      try {
        await fn(pk);
      } catch (e) {
        failures.push(`${items.find((x) => x.id === pk)?.name ?? pk}: ${errorText(e)}`);
      }
    }
    reload();
    if (failures.length) setErrors(failures);
    else toast(msgOk);
  }
  const plan = (pk: number, hs: string[]) =>
    planPunches(items.find((x) => x.id === pk)?.day ?? null, hs);
  function include(pks: number[], text: string) {
    const hs = parseHours(text);
    if (!hs.length) return;
    if (hs.some((h) => !h)) return toast("Hora inválida: use HH:MM (ex.: 08:00 ou 0800).", "erro");
    const hours = hs as string[];
    withClosed(pks, () => {
      if (pks.some((pk) => plan(pk, hours).some((x) => x.dayOffset)))
        return setRollover({ pks, hours });
      void storeInclusion(pks, hours, false);
    });
  }
  async function storeInclusion(pks: number[], hours: string[], sameDay: boolean) {
    await inBatch(
      pks,
      (pk) =>
        timesheetService.includePunches({
          employeeId: pk,
          date: day,
          hours: plan(pk, hours).map((x) => ({
            time: x.time,
            dayOffset: sameDay ? 0 : x.dayOffset,
          })),
        }),
      `${hours.length} batida(s) incluída(s) em ${pks.length} colaborador(es).`,
    );
    setInclusion((o) => {
      const c = { ...o };
      for (const pk of pks) delete c[pk];
      return c;
    });
  }
  function clockPunchAction(pk: number, m: DailyPunch) {
    if (m.type === "F")
      return toast(
        "F.M. é a falta de marcação gerada pelo cálculo: inclua a batida que falta.",
        "erro",
      );
    const [action, name] =
      m.type === "O"
        ? ["disregard", "Desconsiderar"]
        : m.type === "D"
          ? ["restore", "Restaurar"]
          : ["delete", "Excluir"];
    setQuestion({
      title: `${name} batida`,
      text: `${name} a batida ${m.time} de ${items.find((x) => x.id === pk)?.name ?? ""} em ${formatDateBr(day)}?`,
      ok: name,
      danger: action !== "restore",
      action: () =>
        withClosed(
          [pk],
          () =>
            void inBatch(
              [pk],
              () => timesheetService.punchAction(m.id, action),
              `Batida ${m.time}: ${name.toLowerCase()} feito.`,
            ),
        ),
    });
  }
  function recalculateDay(pks: number[]) {
    if (day > todayIso()) return toast("Dia futuro não é calculado.", "erro");
    void inBatch(
      pks,
      (pk) => timesheetService.calculate(pk, day, day),
      `Dia recalculado para ${pks.length} colaborador(es).`,
    );
  }
  function excuse(pks: number[], r: ExcuseResult) {
    withClosed(
      pks,
      () =>
        void inBatch(
          pks,
          (pk) =>
            timesheetService.allowance({
              employeeId: pk,
              dates: [day],
              sourceEventId: r.source,
              targetEventId: r.target,
              justificationId: r.justification,
              wholeDay: !r.hours,
              hours: r.hours || null,
            }),
          `Abono lançado em ${pks.length} colaborador(es).`,
        ),
    );
  }
  const toggle = (pk: number, checked: boolean) =>
    setSel((s) => {
      const k = new Set(s);
      if (checked) k.add(pk);
      else k.delete(pk);
      return k;
    });
  const everyone = vis.length > 0 && vis.every((x) => sel.has(x.id));
  return {
    companies,
    error,
    effectiveCompany,
    setCompany,
    day,
    setDay,
    filter,
    setFilter,
    search,
    setSearch,
    data,
    listError,
    sel,
    setSel,
    toggle,
    inclusion,
    setInclusion,
    question,
    setQuestion,
    dialog,
    setDialog,
    rollover,
    setRollover,
    errors,
    setErrors,
    reload,
    items,
    vis,
    without,
    pendingItem,
    d0,
    everyone,
    include,
    storeInclusion,
    clockPunchAction,
    recalculateDay,
    excuse,
  };
}
