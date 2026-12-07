import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import {
  clone,
  lowHourBankTransfers,
  lowTransferQuestion,
  parameterBody,
  tabHasError,
  type OvertimeTable,
  type PairList,
  type Param,
  type Tab,
} from "../../utils/registrations/parameters";
import {
  loadEvents,
  nextCode,
  useFieldErrors,
  useDirty,
  type EventItem,
  type Question,
} from "./shared";
import { getRegistration, listRegistrations, saveRegistration } from "../../service/registrations";

/** item de GET /api/registrations/overtimeTables (OvertimeTableSummaryDTO) */
export type OvertimeTableItem = { id: number; code: number; description: string; type: "D" | "N" };

/** editor completo: carrega (ou duplica) o parâmetro, altera as abas, troca tabelas de HE e salva */
export function useParameterEditor(
  id: number,
  duplicate: boolean,
  list: PairList[],
  onSaved: (id: number) => void,
) {
  const toast = useToast();
  const { sujo: dirty, setSujo: setDirty, podeSair: canLeave } = useDirty();
  const errors = useFieldErrors();
  const [events, setEvents] = useState<EventItem[]>([]);
  const [overtimeTables, setOvertimeTables] = useState<Array<OvertimeTableItem>>([]);
  const [p, setP] = useState<Param | null>(null);
  const [tab, setTab] = useState<Tab>("eventos");
  const [question, setQuestion] = useState<Question | null>(null);
  const [saving, setSaving] = useState(false);
  const saveId = duplicate ? null : id;
  useEffect(() => {
    let alive = true;
    (async () => {
      const [ev, th, r] = await Promise.all([
        loadEvents(true),
        listRegistrations<OvertimeTableItem[]>("overtimeTables"),
        getRegistration<Param>("parameters", id),
      ]);
      if (!alive) return;
      setEvents(ev);
      setOvertimeTables(Array.isArray(th) ? th : []);
      const x = { ...r, events: r.events ?? {} };
      if (duplicate) {
        setP({ ...x, code: nextCode(list), description: x.description + " (cópia)" });
        setDirty(true);
      } else setP(x);
    })().catch((e: unknown) => toast(errorText(e), "erro"));
    return () => {
      alive = false;
    };
  }, [id, duplicate, list, toast, setDirty]);
  const refresh = (f: (x: Param) => Param) => {
    setP((x) => (x ? f(x) : x));
    setDirty(true);
  };
  const setCalc = (k: string, v: unknown) =>
    refresh((x) => ({ ...x, calculations: { ...x.calculations, [k]: v } }));
  const setHourBank = (k: string, v: unknown) =>
    refresh((x) => ({ ...x, hourBank: { ...x.hourBank, [k]: v } }));
  const setMonthly = (k: string, v: unknown) =>
    refresh((x) => ({ ...x, monthly: { ...x.monthly, [k]: v } }));
  async function switchTable(type: "D" | "N", v: string) {
    setCalc(type === "D" ? "dayOvertimeTableId" : "nightOvertimeTableId", v ? Number(v) : null);
    const t = v ? await getRegistration<OvertimeTable>("overtimeTables", v) : null;
    refresh((x) => ({ ...x, [type === "D" ? "dayOvertimeTable" : "nightOvertimeTable"]: t }));
  }
  async function save() {
    if (!p) return;
    const body: Param = clone(p);
    const hourBankPct = lowHourBankTransfers(body.hourBank);
    if (hourBankPct.length && !window.confirm(lowTransferQuestion(body.hourBank, hourBankPct)))
      return;
    if (duplicate)
      for (const k of ["dayOvertimeTable", "nightOvertimeTable"] as const) {
        const t = body[k];
        if (
          t?.id &&
          window.confirm(
            `Criar uma cópia da ${k === "dayOvertimeTable" ? "tabela diurna" : "tabela noturna"} para este novo parâmetro?\n(Cancelar = usar a mesma tabela do parâmetro original; alterações nela valem para os dois.)`,
          )
        )
          body[k] = {
            ...t,
            id: null,
            code: nextCode(overtimeTables) + (k === "dayOvertimeTable" ? 0 : 1),
            description: `CD_PAR: ${body.code} | ${body.description}`.slice(0, 100),
          };
      }
    setSaving(true);
    errors.limpar();
    try {
      const r = await saveRegistration<{ id: number; message?: string }>(
        "parameters",
        saveId,
        parameterBody(body),
      );
      setDirty(false);
      toast(r.message ?? "Salvo.");
      onSaved(r.id);
    } catch (e) {
      errors.mostrar(e);
    } finally {
      setSaving(false);
    }
  }
  const tabWithError = (a: Tab) => tabHasError(a, errors.campos);
  return {
    toast,
    dirty,
    setDirty,
    canLeave,
    errors,
    events,
    overtimeTables,
    p,
    tab,
    setTab,
    question,
    setQuestion,
    saving,
    saveId,
    refresh,
    setCalc,
    setHourBank,
    setMonthly,
    switchTable,
    save,
    tabWithError,
  };
}

export type ParameterEditorState = ReturnType<typeof useParameterEditor>;
