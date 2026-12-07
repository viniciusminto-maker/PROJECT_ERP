/* Estado, carga e ações da Nova manutenção (colaboradores, lotes e o que alterar) */
import { useCallback, useEffect, useState } from "react";
import { routinesService } from "../../service/routines";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Question } from "../timesheet/Dialogs";
import {
  applyBody,
  canApply,
  initialValues,
  type SupportData,
} from "../../utils/routines/maintenance";

/** colaborador de GET /api/routines/maintenance/persons */
export interface PersonM {
  personId: number;
  name: string;
  payrollCode?: string | null;
  badge?: number | string | null;
  company?: string | null;
  department?: string | null;
  jobTitle?: string | null;
  workday?: string | null;
  parameter?: string | null;
  dismissed?: boolean;
}
/** lote salvo (GET /api/routines/maintenance/batches) */
export interface MaintenanceBatch {
  id: number;
  name: string;
  who?: string | null;
  personCount: number;
}
/** resultado de POST /api/routines/maintenance/apply */
export interface ApplyResult {
  sequence: number;
  changedCount: number;
  message: string;
  ignored: Array<{ personId: number; name: string; reason: string }>;
  warnings?: string[];
}
/**
 * filtro da lista: as chaves já são os parâmetros de GET /api/routines/maintenance/persons (companyId,
 * departmentId, jobTitleId, costCenterId, scheduleId, rosterId, parameterId, status, q, batchId)
 */
export const maintenanceMemory: {
  filtro: Record<string, string>;
  marcados: Set<number>;
  aba: "nova" | "hist";
} = {
  filtro: {},
  marcados: new Set(),
  aba: "nova",
};
const memory = maintenanceMemory;

export function useMaintenanceNew(supportData: SupportData) {
  const toast = useToast();
  const [filter, setFilterState] = useState<Record<string, string>>(memory.filtro);
  const [q, setQ] = useState(memory.filtro.q ?? "");
  const [persons, setPersons] = useState<PersonM[] | null>(null);
  const [checkedItems, setCheckedState] = useState<Set<number>>(memory.marcados);
  const [batches, setBatches] = useState<MaintenanceBatch[]>([]);
  const [op, setOp] = useState("");
  const [v, setV] = useState<Record<string, string>>({});
  const [res, setRes] = useState<ApplyResult | null>(null);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [batchName, setBatchName] = useState<string | null>(null);
  const [question, setQuestion] = useState<Question | null>(null);
  const [n, setN] = useState(0);
  const setFilter = (f: Record<string, string>) => {
    memory.filtro = f;
    setFilterState(f);
  };
  const setCheckedItems = (s: Set<number>) => {
    memory.marcados = s;
    setCheckedState(s);
  };
  const loadBatches = useCallback(
    () => routinesService.maintenanceBatches<MaintenanceBatch[]>().then((r) => setBatches(r ?? [])),
    [],
  );
  useEffect(() => {
    loadBatches().catch(() => {});
  }, [loadBatches]);
  useEffect(() => {
    const t = setTimeout(() => {
      if ((filter.q ?? "") !== q) setFilter({ ...filter, q });
    }, 350);
    return () => clearTimeout(t);
  }, [q, filter]);
  useEffect(() => {
    let alive = true;
    const p = new URLSearchParams(Object.entries(filter).filter(([, x]) => x));
    routinesService
      .maintenancePersons<PersonM[]>(p.toString())
      .then((r) => {
        if (!alive) return;
        setPersons(r ?? []);
        if (filter.batchId) setCheckedItems(new Set((r ?? []).map((x) => x.personId))); // lote escolhido = já vem tudo marcado
      })
      .catch((e: unknown) => alive && toast(errorText(e), "erro"));
    return () => {
      alive = false;
    };
  }, [filter, n, toast]);
  const option = supportData.options.find((x) => String(x.code) === op);
  const l = persons ?? [];
  const inList = l.filter((p) => checkedItems.has(p.personId)).length;
  const ok = canApply(option, checkedItems.size, v);
  function chooseOption(code: string) {
    setOp(code);
    const o = supportData.options.find((x) => String(x.code) === code);
    setV(initialValues(o, supportData.situations));
  }
  async function apply() {
    setConfirmOpen(false);
    if (!option) return;
    try {
      const j = await routinesService.applyMaintenance<ApplyResult>(
        applyBody(option.code, [...checkedItems], v),
      );
      toast(j.message);
      setRes(j);
      setN((x) => x + 1);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  const batch = batches.find((x) => String(x.id) === String(filter.batchId ?? ""));
  function askDeleteBatch() {
    if (!batch) return;
    setQuestion({
      title: "Excluir lote",
      text: `Excluir o lote ${batch.name}? Os colaboradores não mudam.`,
      ok: "Excluir",
      danger: true,
      action: () =>
        routinesService
          .deleteMaintenanceBatch(batch.id)
          .then((r) => {
            toast(r.message ?? "Lote excluído.");
            setFilter({ ...filter, batchId: "" });
            void loadBatches();
          })
          .catch((e: unknown) => toast(errorText(e), "erro")),
    });
  }
  async function saveBatch() {
    try {
      const j = await routinesService.saveMaintenanceBatch({
        name: batchName,
        personIds: [...checkedItems],
      });
      toast(j.message ?? "Lote salvo.");
      setBatchName(null);
      await loadBatches();
      setFilter({ ...filter, batchId: String(j.id) });
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return {
    toast,
    filter,
    setFilter,
    q,
    setQ,
    persons,
    checkedItems,
    setCheckedItems,
    batches,
    op,
    v,
    setV,
    res,
    confirmOpen,
    setConfirmOpen,
    batchName,
    setBatchName,
    question,
    setQuestion,
    option,
    l,
    inList,
    ok,
    chooseOption,
    apply,
    batch,
    askDeleteBatch,
    saveBatch,
  };
}
