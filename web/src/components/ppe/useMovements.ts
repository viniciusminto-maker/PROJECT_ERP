/* EPI › Movimentos: filtros, lista, marcação para baixar termos em lote e conclusão dos pendentes */
import { useCallback, useEffect, useState } from "react";
import { ppeService } from "../../service/ppe";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Question } from "../timesheet/Dialogs";
import { filledQuery } from "../../utils/ppe/files";
import type { ConfirmData, MovementSummary } from "../../model/ppe";
import { download } from "./files";
import { movementFilter } from "./movementFilter";

export type Movement = MovementSummary;

export function useMovements() {
  const toast = useToast();
  const [f, setF] = useState(movementFilter.atual);
  const [applied, setApplied] = useState(movementFilter.atual);
  const [list, setList] = useState<Movement[] | null>(null);
  const [error, setError] = useState("");
  const [sel, setSel] = useState<Set<number>>(new Set());
  const [n, setN] = useState(0);
  const [question, setQuestion] = useState<Question | null>(null);
  const [finishingId, setFinishingId] = useState<number | null>(null);
  const [generating, setGenerating] = useState("");
  const reload = useCallback(() => setN((x) => x + 1), []);
  useEffect(() => {
    movementFilter.atual = applied;
    let alive = true;
    const qs = filledQuery(applied);
    ppeService
      .movements(qs)
      .then((r) => {
        if (alive) {
          setList(r ?? []);
          setSel(new Set());
        }
      })
      .catch((e: unknown) => alive && setError(errorText(e)));
    return () => {
      alive = false;
    };
  }, [applied, n]);
  const withTerm = (list ?? []).filter((x) => x.completedAt);
  const applyFilter = (isNew = f) => {
    if (isNew.from && isNew.to && isNew.from > isNew.to)
      return toast("A data inicial não pode ser maior que a final.", "erro");
    setApplied({ ...isNew });
  };
  async function batch(format: "zip" | "pdf") {
    setGenerating(format);
    try {
      await download("/api/ppe/movements/terms", "termos-epi." + format, {
        ids: [...sel],
        format,
      });
      toast(`${sel.size} termo(s) baixado(s).`);
    } catch (e) {
      toast(errorText(e), "erro");
    } finally {
      setGenerating("");
    }
  }
  async function onDone(confirmData: ConfirmData) {
    const id = finishingId;
    setFinishingId(null);
    try {
      const r = await ppeService.completeMovement(id, confirmData);
      toast(r.message ?? "Concluído.");
      reload();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  const sel1 = (k: keyof typeof f, v: string) => {
    const isNew = { ...f, [k]: v };
    setF(isNew);
    applyFilter(isNew);
  };
  return {
    toast,
    f,
    setF,
    setApplied,
    list,
    error,
    sel,
    setSel,
    question,
    setQuestion,
    finishingId,
    setFinishingId,
    generating,
    reload,
    withTerm,
    applyFilter,
    batch,
    onDone,
    sel1,
  };
}
