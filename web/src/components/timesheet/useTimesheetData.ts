/* Estado e carga do tratamento de ponto: colaboradores, grade, foto, destaque e navegação (Alt + ← / →) */
import { useCallback, useEffect, useRef, useState } from "react";
import { useLocation } from "react-router";
import { timesheetService } from "../../service/timesheet";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { lastPk, storeLS } from "../../utils/timesheet/storage";
import { navigationRequest } from "../../utils/timesheet/navigation";
import type { Sugs } from "../../utils/timesheet/grid";
import type { Employee, Grid, TimesheetOptions } from "../../model/timesheet";
import type { Dialog, Editing, GridRequest, PunchMenuState, Question } from "./types";

export function useTimesheetData() {
  const toast = useToast();
  const place = useLocation();
  // vindo do cadastro ("Tratamento de ponto"): abre esse colaborador; vale só na abertura da tela
  const navRequest = useRef(navigationRequest(place.state));
  const [list, setList] = useState<Employee[]>([]);
  const [listError, setListError] = useState("");
  const [idx, setIdx] = useState(-1);
  const [options, setOptions] = useState<TimesheetOptions | null>(null);
  const [manual, setManual] = useState(false);
  const [request, setRequest] = useState<GridRequest | null>(null);
  const [response, setResponse] = useState<{
    request: GridRequest;
    grid?: Grid;
    error?: string;
  } | null>(null);
  const [start, setStart] = useState("");
  const [end, setEnd] = useState("");
  const [sel, setSel] = useState<Set<string>>(new Set());
  const [lastSelected, setLastSelected] = useState<string | null>(null);
  const [openItems, setOpenItems] = useState<Set<string>>(new Set());
  const [sugs, setSugs] = useState<Sugs | null>(null);
  const [dialog, setDialog] = useState<Dialog | null>(null);
  const [question, setQuestion] = useState<Question | null>(null);
  const [alertMsg, setAlertMsg] = useState<{ title: string; text: string } | null>(null);
  const [menu, setMenu] = useState<PunchMenuState | null>(null);
  const [editing, setEditing] = useState<Editing>(null);
  const [photo, setPhoto] = useState<{ pk: number; url: string } | null>(null);
  const focus = useRef<string | null>(null);
  const gridEl = useRef<HTMLDivElement>(null);
  const confirmed = useRef(new Set<string>());

  const c = list[idx];
  const grid = response?.grid ?? null;
  const loading = !!request && response?.request !== request;
  const pk = c?.id ?? 0;

  /* ---------- carga ---------- */
  useEffect(() => {
    timesheetService
      .employees()
      .then((items) => {
        setList(items);
        const targetPk = navRequest.current?.pk ?? lastPk();
        const i = Math.max(
          0,
          items.findIndex((x) => x.id === targetPk),
        );
        const first = items[i];
        setIdx(first ? i : -1);
        const pn = navRequest.current;
        const withPeriod = !!(pn?.start && pn.end && first && pn.pk === first.id);
        if (withPeriod) setManual(true);
        if (first)
          setRequest({
            pk: first.id,
            start: withPeriod ? (pn?.start ?? "") : "",
            end: withPeriod ? (pn?.end ?? "") : "",
            showDisregarded: true,
            n: 0,
          });
      })
      .catch((e: unknown) => setListError(errorText(e)));
    timesheetService
      .options()
      .then((o) => setOptions(o))
      .catch((e: unknown) => setListError("Opções do tratamento: " + errorText(e)));
  }, []);

  useEffect(() => {
    if (!request) return;
    let alive = true;
    storeLS("pk", request.pk);
    const hasPeriod = !!(request.start && request.end);
    timesheetService
      .grid({
        employeeId: request.pk,
        showDisregarded: request.showDisregarded,
        start: hasPeriod ? request.start : undefined,
        end: hasPeriod ? request.end : undefined,
      })
      .then((g) => {
        if (!alive) return;
        setResponse({ request, grid: g });
        setStart(g.period.start);
        setEnd(g.period.end);
        setSel((s) => new Set([...s].filter((d) => g.days.some((x) => x.date === d))));
      })
      .catch((e: unknown) => alive && setResponse({ request, error: errorText(e) }));
    return () => {
      alive = false;
    };
  }, [request]);

  // foto do colaborador (protegida: vem como blob)
  useEffect(() => {
    if (!pk) return;
    let url = "";
    let alive = true;
    timesheetService
      .employeePhoto(pk)
      .then((u) => {
        url = u;
        if (alive) setPhoto({ pk, url: u });
        else URL.revokeObjectURL(u);
      })
      .catch(() => {});
    return () => {
      alive = false;
      if (url) URL.revokeObjectURL(url);
    };
  }, [pk]);

  // depois de uma alteração: volta ao dia que estava sendo mexido e destaca
  useEffect(() => {
    const day = focus.current;
    if (!day || !response?.grid) return;
    focus.current = null;
    const tr = gridEl.current?.querySelector<HTMLTableRowElement>(`tr[data-dia="${day}"]`);
    if (!tr) return;
    const r = tr.getBoundingClientRect();
    if (r.top < 80 || r.bottom > innerHeight - 20) tr.scrollIntoView({ block: "center" });
    tr.classList.add("tr-flash");
    const t = setTimeout(() => tr.classList.remove("tr-flash"), 1800);
    return () => clearTimeout(t);
  }, [response]);

  const handleOpen = useCallback(
    (i: number, period?: { start: string; end: string }) => {
      const x = list[i];
      if (!x) return;
      setIdx(i);
      setSel(new Set());
      setOpenItems(new Set());
      setSugs(null);
      setEditing(null);
      setRequest((p) => ({
        pk: x.id,
        start: period?.start ?? (manual ? (p?.start ?? "") : ""),
        end: period?.end ?? (manual ? (p?.end ?? "") : ""),
        showDisregarded: p?.showDisregarded ?? true,
        n: 0,
      }));
    },
    [list, manual],
  );
  const navigateTo = useCallback(
    (d: number) => {
      const n = idx + d;
      if (!list.length) return;
      if (n < 0 || n >= list.length)
        return toast(
          d < 0
            ? "Este é o primeiro colaborador da lista."
            : "Este é o último colaborador da lista.",
        );
      handleOpen(n);
    },
    [idx, list.length, handleOpen, toast],
  );

  // Alt + ← / → troca de colaborador
  useEffect(() => {
    const k = (e: KeyboardEvent) => {
      if (!e.altKey || dialog) return;
      if (e.key === "ArrowLeft") {
        e.preventDefault();
        navigateTo(-1);
      }
      if (e.key === "ArrowRight") {
        e.preventDefault();
        navigateTo(1);
      }
    };
    window.addEventListener("keydown", k);
    return () => window.removeEventListener("keydown", k);
  }, [navigateTo, dialog]);

  const newJustification = async (): Promise<string | null> => {
    const d = window.prompt(
      "Nova justificativa de batida (ex.: ESQUECEU DE BATER, RELÓGIO COM DEFEITO):",
    );
    if (!d?.trim()) return null;
    try {
      const r = await timesheetService.createPunchJustification(d.trim());
      setOptions((o) =>
        o && !o.punchReasons.some((j) => j.id === r.id)
          ? {
              ...o,
              punchReasons: [
                ...o.punchReasons,
                { id: r.id, code: r.code, description: r.description },
              ].sort((a, b) => a.description.localeCompare(b.description, "pt-BR")),
            }
          : o,
      );
      toast(
        r.alreadyExisted
          ? "Essa justificativa já existia: foi escolhida."
          : "Justificativa criada e escolhida.",
      );
      return String(r.id);
    } catch (e) {
      toast(errorText(e), "erro");
      return null;
    }
  };

  /** dia a destacar depois da próxima carga da grade */
  const setFocusDay = (day: string | null) => {
    focus.current = day;
  };

  return {
    toast,
    place,
    navRequest,
    list,
    setList,
    listError,
    setListError,
    idx,
    setIdx,
    options,
    setOptions,
    manual,
    setManual,
    request,
    setRequest,
    response,
    setResponse,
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
    setPhoto,
    setFocusDay,
    newJustification,
    gridEl,
    confirmed,
    c,
    grid,
    loading,
    pk,
    handleOpen,
    navigateTo,
  };
}
