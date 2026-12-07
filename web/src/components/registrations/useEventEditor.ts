import { useCallback, useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { loadEvents, nextCode, useFieldErrors, useDirty, type Question } from "./shared";
import { eventBody } from "../../utils/registrations/others";
import type { EventListItem, Summary } from "./othersTypes";
import { getRegistration, listRegistrations, saveRegistration } from "../../service/registrations";

/** edição de um evento: carrega, guarda as mudanças, eventos de resumo e salva */
export function useEventEditor(
  id: number | null,
  list: EventListItem[],
  onSaved: (id: number) => void,
) {
  const toast = useToast();
  const { sujo: dirty, setSujo: setDirty, podeSair: canLeave } = useDirty();
  const errors = useFieldErrors();
  const [e, setE] = useState<Record<string, string | number | boolean | null> | null>(
    id
      ? null
      : {
          code: nextCode(list),
          description: "",
          factor: "",
          category: "",
          summaryId: null,
          suggestionKind: "",
          inconsistencyKind: "",
          web: true,
        },
  );
  const [summaries, setSummaries] = useState<Summary[]>([]);
  const [editSummary, setEditSummary] = useState<Summary | "novo" | null>(null);
  const [question, setQuestion] = useState<Question | null>(null);
  const [saving, setSaving] = useState(false);
  const loadSummaries = useCallback(
    () =>
      listRegistrations<Summary[]>("summaries").then((r) =>
        setSummaries(Array.isArray(r) ? r : []),
      ),
    [],
  );
  useEffect(() => {
    loadSummaries().catch(() => {});
    if (id)
      getRegistration<Record<string, string | number | boolean | null>>("eventRegistrations", id)
        .then((r) =>
          setE({
            ...r,
            factor: r.factor ? String(r.factor).replace(".", ",") : "",
            category: r.category ?? "",
            suggestionKind: r.suggestionKind ?? "",
            inconsistencyKind: r.inconsistencyKind ?? "",
          }),
        )
        .catch((err: unknown) => toast(errorText(err), "erro"));
  }, [id, toast, loadSummaries]);
  const change = (k: string, v: string | boolean | number | null) => {
    setE((x) => (x ? { ...x, [k]: v } : x));
    setDirty(true);
  };
  async function save() {
    if (!e) return;
    setSaving(true);
    errors.limpar();
    try {
      const r = await saveRegistration<{ id: number; message?: string }>(
        "eventRegistrations",
        id,
        eventBody(e),
      );
      setDirty(false);
      toast(r.message ?? "Salvo.");
      loadEvents(true).catch(() => {});
      onSaved(r.id);
    } catch (err) {
      errors.mostrar(err);
    } finally {
      setSaving(false);
    }
  }
  return {
    toast,
    dirty,
    setDirty,
    canLeave,
    errors,
    e,
    summaries,
    editSummary,
    setEditSummary,
    question,
    setQuestion,
    saving,
    loadSummaries,
    change,
    save,
  };
}
