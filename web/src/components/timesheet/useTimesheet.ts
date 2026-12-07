/* Ações do tratamento de ponto (escrita, seleção, barra de ações, batidas e edição na grade) */
import { useMemo } from "react";
import { useTimesheetData } from "./useTimesheetData";
import { timesheetService } from "../../service/timesheet";
import { errorText, formatDateBr } from "../../utils/format";
import { findOption, parseTimes, select, type ParsedTime } from "../../utils/timesheet/hours";
import { dayFieldUrl, fieldList, FIELD_NAME } from "../../utils/timesheet/dayFields";
import { punchActionUrl } from "../../utils/timesheet/fixPunch";
import { approvalBody, approvalItems, suggestionMap, toggled } from "../../utils/timesheet/grid";
import type { Punch, TimesheetResultDTO } from "../../model/timesheet";
import type { DaysAction, Dialog, Execute } from "./types";

export function useTimesheet() {
  const {
    toast,
    list,
    listError,
    idx,
    options,
    newJustification,
    setManual,
    request,
    setRequest,
    response,
    start,
    setStart,
    end,
    setEnd,
    sel,
    setSel,
    lastSelected,
    setLastSelected,
    openItems,
    setOpenItems,
    sugs,
    setSugs,
    dialog,
    setDialog,
    question,
    setQuestion,
    alertMsg,
    setAlertMsg,
    menu,
    setMenu,
    editing,
    setEditing,
    photo,
    setFocusDay,
    gridEl,
    confirmed,
    c,
    grid,
    loading,
    pk,
    handleOpen,
    navigateTo,
  } = useTimesheetData();

  const reload = () => setRequest((p) => (p ? { ...p, n: p.n + 1 } : p));

  /* ---------- escrita ---------- */
  // primeira alteração num período já fechado: confirma que vai precisar de um novo fechamento
  const confirmClosed = (): boolean => {
    if (!grid?.alreadyClosed) return true;
    const k = grid.employee.id + ":" + grid.period.start;
    if (confirmed.current.has(k)) return true;
    const ok = window.confirm(
      "Este período JÁ FOI FECHADO.\n\nSe alterar, será preciso fazer um NOVO FECHAMENTO do período (ele substitui o anterior e refaz a transferência do banco de horas).\n\nContinuar com a alteração?",
    );
    if (ok) confirmed.current.add(k);
    return ok;
  };
  const call = async (url: string, body?: unknown): Promise<TimesheetResultDTO> => {
    if (!confirmClosed()) throw new Error("Alteração cancelada: o período já está fechado.");
    return timesheetService.action(url, body);
  };
  const finish = (j: TimesheetResultDTO) => {
    toast(j.message ?? "Feito");
    if (j.warning) setAlertMsg({ title: "Atenção", text: j.warning });
    reload();
  };
  const execute: Execute = async (url, body) => {
    try {
      finish(await call(url, body));
      return true;
    } catch (e) {
      setAlertMsg({ title: "Não foi possível concluir", text: errorText(e) });
      return false;
    }
  };

  /* ---------- seleção ---------- */
  const selectedDates = useMemo(() => [...sel].sort(), [sel]);
  const toggleDay = (day: string, interval: boolean) => {
    if (!grid) return;
    setSel((s) =>
      select(
        s,
        grid.days.map((d) => d.date),
        day,
        lastSelected,
        interval,
      ),
    );
    setLastSelected(day);
  };
  const everyone = !!grid && grid.days.length > 0 && grid.days.every((d) => sel.has(d.date));
  const toggleAll = () =>
    grid && setSel(everyone ? new Set() : new Set(grid.days.map((d) => d.date)));
  /** vale para todos os dias marcados, se o dia clicado estiver entre eles */
  const target = (day: string) => (sel.has(day) && sel.size > 1 ? selectedDates : [day]);
  const summary = `${selectedDates.length} dia(s): ${selectedDates.slice(0, 4).map(formatDateBr).join(", ")}${selectedDates.length > 4 ? "…" : ""}`;

  const include = (
    dates: string[],
    focusDay: string,
    pre?: Record<string, string>,
    all?: string,
  ) => {
    if (!grid || !options) return;
    if (!options.punchReasons.length) {
      void newJustification();
      return;
    }
    setFocusDay(focusDay);
    setDialog({
      t: "include",
      request: { days: grid.days.filter((d) => dates.includes(d.date)), focus: focusDay, pre, all },
    });
  };

  /* ---------- barra de ações ---------- */
  async function suggest() {
    if (!c) return;
    try {
      const r = await timesheetService.suggestions(c.id, start, end);
      const list = r.suggestions ?? [];
      if (!list.length) {
        setSugs(null);
        return toast("Nenhum dia com falta de marcação para sugerir neste período.");
      }
      setSugs(suggestionMap(list));
      toast(
        `${list.length} dia(s) com sugestão. Confira em verde e aprove ou recuse na barra acima.`,
      );
    } catch (e) {
      setAlertMsg({ title: "Sugestões", text: errorText(e) });
    }
  }
  function requestApproval(checkedOnly: boolean) {
    if (!sugs) return;
    const items = approvalItems(sugs, sel, checkedOnly);
    if (!items.length)
      return toast("Marque na caixinha os dias cujas sugestões deseja aprovar.", "erro");
    const nb = items.reduce((s, x) => s + x.include.length, 0);
    const nd = items.reduce((s, x) => s + x.disregard.length, 0);
    setDialog({
      t: "approve",
      items,
      text: `Incluir ${nb} batida(s)${nd ? ` e desconsiderar ${nd} repetida(s)` : ""} em ${items.length} dia(s)?`,
    });
  }
  async function approve(items: Extract<Dialog, { t: "approve" }>["items"], justification: number) {
    if (
      await execute("/api/timesheet/suggestions/approve", {
        employeeId: pk,
        items: approvalBody(items),
        justificationId: justification,
      })
    ) {
      setSugs((s) => {
        if (!s) return s;
        const n = new Map(s);
        for (const it of items) n.delete(it.date);
        return n.size ? n : null;
      });
    }
  }
  function calculate() {
    if (!c || !options) return;
    if (!options.engine.calculation)
      return setAlertMsg({
        title: "Cálculo",
        text: "O motor de cálculo ainda está em migração. Assim que ele for liberado, este botão recalcula o período.",
      });
    setQuestion({
      title: "Calcular período",
      text: `Recalcular ${c.name} de ${formatDateBr(start)} a ${formatDateBr(end)}? Os abonos já lançados são mantidos.`,
      ok: "Calcular",
      action: () => void execute("/api/timesheet/calculate", { employeeId: pk, start, end }),
    });
  }
  function daysAction(t: DaysAction) {
    if (!options || !selectedDates.length)
      return toast("Marque pelo menos um dia na caixinha à esquerda.", "erro");
    setFocusDay(selectedDates[0] ?? null);
    if (t === "allowance" && !options.engine.allowance)
      return setAlertMsg({ title: "Abono", text: "A rotina de abono ainda está em migração." });
    if (t === "posting" && !options.engine.posting)
      return setAlertMsg({
        title: "Lançamento manual",
        text: "A rotina de lançamento manual ainda está em migração.",
      });
    if (t === "restore" && !options.engine.calculation)
      return setAlertMsg({
        title: "Restaurar",
        text: "A restauração usa o motor de cálculo, que ainda está em migração.",
      });
    if (t === "atividade" || t === "horario" || t === "parametro")
      return setDialog({ t: "change", field: t });
    setDialog({ t });
  }

  /* ---------- clique numa batida ---------- */
  function punchAction(
    a: "desconsiderar" | "restaurar" | "excluir" | "corrigir" | "incluir",
    m: Punch,
    day: string,
  ) {
    setMenu(null);
    setFocusDay(day);
    if (a === "incluir") return include(target(day), day);
    if (a === "corrigir") return setDialog({ t: "fix", punch: m, day });
    if (a === "restaurar") return void execute(punchActionUrl(m.id, "restore"));
    if (a === "desconsiderar")
      return setQuestion({
        title: "Desconsiderar batida",
        text: `A batida ${m.time} do relógio deixará de contar no cálculo (ela continua guardada, como exige a Portaria 671). Confirmar?`,
        ok: "Desconsiderar",
        action: () => void execute(punchActionUrl(m.id, "disregard")),
      });
    setQuestion({
      title: "Excluir batida",
      text: `Excluir a batida ${m.type === "F" ? "F.M." : m.time} incluída manualmente?`,
      ok: "Excluir",
      danger: true,
      action: () => void execute(punchActionUrl(m.id, "delete")),
    });
  }

  /* ---------- edição direta na grade ---------- */
  function confirmInline(value: string) {
    if (!editing || !options) return;
    const { field, day } = editing;
    const v = value.trim();
    if (!v) return setEditing(null);
    const dates = target(day);
    setFocusDay(day);
    if (field === "add") {
      const r = parseTimes(v);
      if ("error" in r) return toast("Hora inválida: " + r.error, "erro");
      setEditing(null);
      return include(
        dates,
        day,
        { [day]: r.times.map((h) => h.time).join(" ") },
        dates.length > 1 ? v : undefined,
      );
    }
    const name = FIELD_NAME[field];
    const x = findOption(fieldList(options, field), v);
    if (x === "multiple")
      return toast(`Mais de um(a) ${name} com esse nome: escolha na lista.`, "erro");
    if (!x) return toast(`Nenhum(a) ${name} encontrado(a) com "${v}".`, "erro");
    setEditing(null);
    const apply = () =>
      void execute(dayFieldUrl(field), {
        employeeId: pk,
        dates,
        value: Number(x.value),
      });
    if (dates.length > 1)
      setQuestion({
        title: `Trocar ${name}`,
        text: `Aplicar "${x.code} – ${x.name}" nos ${dates.length} dias marcados?`,
        ok: "Aplicar",
        action: apply,
      });
    else apply();
  }

  /* ---------- tela ---------- */
  const companyPeriod = () => {
    setManual(false);
    setRequest((p) => p && { ...p, start: "", end: "", n: p.n + 1 });
  };
  const loadPeriod = () => {
    if (!start || !end || start > end)
      return toast("Informe um período válido (De até Até).", "erro");
    setManual(true);
    setRequest((p) => p && { ...p, start, end, n: p.n + 1 });
  };
  const toggleFm = () => setRequest((p) => p && { ...p, showDisregarded: !p.showDisregarded });
  const toggleOpenItem = (d: string) => setOpenItems((s) => toggled(s, d));
  const openPunchMenu = (m: Punch, day: string, el: HTMLElement) => {
    const r = el.getBoundingClientRect();
    setMenu({
      punch: m,
      day,
      x: Math.min(r.left, innerWidth - 240),
      y: r.bottom + 4,
    });
  };
  const eventClick = (day: string) => {
    setSel(new Set([day]));
    setFocusDay(day);
    if (options?.engine.allowance) setDialog({ t: "allowance" });
  };
  const rejectSuggestions = () => {
    setSugs(null);
    toast("Sugestões descartadas.");
  };
  const storeInclusion = async (
    justification: number,
    days: Array<{ date: string; hours: ParsedTime[] }>,
    focusDay: string,
  ) => {
    try {
      const j = await call("/api/timesheet/punches/batch", {
        employeeId: pk,
        justificationId: justification,
        days,
      });
      setDialog(null);
      setFocusDay(focusDay || days[0]?.date || null);
      finish(j);
      return null;
    } catch (e) {
      return errorText(e);
    }
  };

  return {
    list,
    listError,
    idx,
    options,
    request,
    response,
    start,
    setStart,
    end,
    setEnd,
    sel,
    openItems,
    sugs,
    dialog,
    setDialog,
    question,
    setQuestion,
    alertMsg,
    setAlertMsg,
    menu,
    setMenu,
    editing,
    setEditing,
    photo,
    gridEl,
    c,
    grid,
    loading,
    pk,
    handleOpen,
    navigateTo,
    reload,
    call,
    execute,
    newJustification,
    selectedDates,
    toggleDay,
    everyone,
    toggleAll,
    summary,
    include,
    suggest,
    requestApproval,
    approve,
    calculate,
    daysAction,
    punchAction,
    confirmInline,
    companyPeriod,
    loadPeriod,
    toggleFm,
    toggleOpenItem,
    openPunchMenu,
    eventClick,
    rejectSuggestions,
    storeInclusion,
  };
}
